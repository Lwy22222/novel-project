#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""Local BGE embedding worker used by novel-ai-service.

Worker mode (stdin/stdout JSON lines):
  python bge_embed_worker.py --model <model_dir>
  stdin  {"id": 1, "texts": ["..."]}
  stdout {"id": 1, "vectors": [[...], ...]}

Ingest mode:
  python bge_embed_worker.py --model <model_dir> --digest <digest.json> \\
      --qdrant http://127.0.0.1:6333 --collection novel_knowledge_base
"""
from __future__ import annotations

import argparse
import json
import sys
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any, Dict, List, Optional, Sequence, Tuple

import torch
import torch.nn.functional as F
from transformers import AutoModel, AutoTokenizer


def log(message: str) -> None:
    sys.stderr.write(message + "\n")
    sys.stderr.flush()


def load_model(model_path: str):
    path = str(Path(model_path))
    log("loading embedding model from " + path)
    tokenizer = AutoTokenizer.from_pretrained(path, local_files_only=True)
    model = AutoModel.from_pretrained(path, local_files_only=True)
    model.eval()
    return tokenizer, model


def embed_texts(tokenizer, model, texts: Sequence[str]) -> List[List[float]]:
    if not texts:
        return []
    encoded = tokenizer(
        list(texts),
        padding=True,
        truncation=True,
        max_length=512,
        return_tensors="pt",
    )
    with torch.no_grad():
        output = model(**encoded)
        vectors = output.last_hidden_state[:, 0]
        vectors = F.normalize(vectors, p=2, dim=1)
    return vectors.cpu().tolist()


def book_base_id(book_title: str) -> int:
    if book_title == "破云":
        return 1000
    value = 0
    for ch in book_title:
        value = (value * 31 + ord(ch)) & 0xFFFFFFFF
    return ((value % 8000) + 2) * 1000


def from_digest(digest: Dict[str, Any]) -> List[Dict[str, Any]]:
    title = (digest.get("book_title") or "").strip()
    if not title:
        raise ValueError("digest missing book_title")

    points: List[Dict[str, Any]] = []
    next_id = book_base_id(title)

    search_digest = (digest.get("search_digest") or "").strip()
    next_id += 1
    points.append(
        {
            "id": next_id,
            "embed_text": search_digest,
            "payload": {
                "type": "book_summary",
                "book_title": title,
                "genres_and_tags": digest.get("genres_and_tags") or [],
                "search_digest": search_digest,
            },
        }
    )

    profiles = digest.get("character_profiles") or {}
    for protagonist in profiles.get("protagonists") or []:
        name = (protagonist.get("name") or "").strip()
        if not name:
            continue
        summary = (protagonist.get("summary") or "").strip()
        role_type = (protagonist.get("role_type") or "").strip()
        tropes = protagonist.get("trope_labels") or []
        next_id += 1
        embed_parts = [name]
        if role_type:
            embed_parts.append(role_type)
        if tropes:
            embed_parts.append("、".join(tropes))
        if summary:
            embed_parts.append(summary)
        points.append(
            {
                "id": next_id,
                "embed_text": "。".join(embed_parts),
                "payload": {
                    "type": "character",
                    "book_title": title,
                    "character_name": name,
                    "role_type": role_type,
                    "trope_labels": tropes,
                    "summary": summary,
                },
            }
        )

    plot = digest.get("plot_summary") or {}
    for stage in ("beginning", "development", "climax", "ending"):
        content = (plot.get(stage) or "").strip()
        if not content:
            continue
        next_id += 1
        points.append(
            {
                "id": next_id,
                "embed_text": content,
                "payload": {
                    "type": "plot",
                    "book_title": title,
                    "plot_stage": stage,
                    "content": content,
                },
            }
        )
    return points


def http_json(url: str, method: str = "GET", body: Optional[dict] = None) -> dict:
    data = None
    headers = {"Accept": "application/json"}
    if body is not None:
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
        headers["Content-Type"] = "application/json"
    request = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            raw = response.read().decode("utf-8")
            return json.loads(raw) if raw else {}
    except urllib.error.HTTPError as exc:
        raw = exc.read().decode("utf-8", errors="replace")
        raise RuntimeError("Qdrant %s %s failed: %s %s" % (method, url, exc.code, raw)) from exc


def ensure_collection(base_url: str, collection: str, dim: int) -> None:
    info_url = "%s/collections/%s" % (base_url, collection)
    try:
        info = http_json(info_url)
        vectors = (
            info.get("result", {})
            .get("config", {})
            .get("params", {})
            .get("vectors", {})
        )
        size = vectors.get("size")
        if size == dim:
            log("collection %s already exists (dim=%s)" % (collection, size))
            return
        log("recreating collection %s, existing dim=%s expected=%s" % (collection, size, dim))
        http_json(info_url, method="DELETE")
    except RuntimeError as exc:
        if " 404 " not in str(exc):
            raise
    http_json(
        info_url,
        method="PUT",
        body={"vectors": {"size": dim, "distance": "Cosine"}},
    )
    log("created collection %s dim=%s" % (collection, dim))
    for field in ("type", "book_title", "character_name", "plot_stage"):
        try:
            http_json(
                "%s/collections/%s/index" % (base_url, collection),
                method="PUT",
                body={"field_name": field, "field_schema": "keyword"},
            )
        except RuntimeError as exc:
            log("payload index %s skipped: %s" % (field, exc))


def upsert_points(base_url: str, collection: str, points: List[Dict[str, Any]]) -> None:
    payload = {
        "points": [
            {
                "id": item["id"],
                "vector": item["vector"],
                "payload": item["payload"],
            }
            for item in points
        ]
    }
    http_json(
        "%s/collections/%s/points?wait=true" % (base_url, collection),
        method="PUT",
        body=payload,
    )


def ingest(model_path: str, digest_path: str, qdrant_url: str, collection: str) -> None:
    tokenizer, model = load_model(model_path)
    digest = json.loads(Path(digest_path).read_text(encoding="utf-8"))
    documents = from_digest(digest)
    vectors = embed_texts(tokenizer, model, [item["embed_text"] for item in documents])
    if not vectors:
        raise RuntimeError("embedding model returned no vectors")
    dim = len(vectors[0])
    for item, vector in zip(documents, vectors):
        item["vector"] = vector
    ensure_collection(qdrant_url.rstrip("/"), collection, dim)
    upsert_points(qdrant_url.rstrip("/"), collection, documents)
    summary = [
        {"id": item["id"], "type": item["payload"]["type"], "dim": len(item["vector"])}
        for item in documents
    ]
    print(json.dumps({"collection": collection, "points": summary}, ensure_ascii=False, indent=2))


def write_stdout(payload: dict) -> None:
    sys.stdout.write(json.dumps(payload, ensure_ascii=False) + "\n")
    sys.stdout.flush()


def worker_loop(model_path: str) -> None:
    tokenizer, model = load_model(model_path)
    write_stdout({"status": "ready", "dim": 512})
    for raw in sys.stdin:
        line = raw.strip()
        if not line:
            continue
        request = json.loads(line)
        if request.get("cmd") == "shutdown":
            write_stdout({"status": "bye"})
            return
        texts = request.get("texts") or []
        vectors = embed_texts(tokenizer, model, texts)
        write_stdout(
            {
                "id": request.get("id"),
                "vectors": vectors,
                "dim": len(vectors[0]) if vectors else 512,
            }
        )


def parse_args(argv: Optional[Sequence[str]] = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="BGE embedding worker / Qdrant ingest")
    parser.add_argument("--model", required=True, help="local sentence-transformers model directory")
    parser.add_argument("--digest", help="book digest JSON to upsert into Qdrant")
    parser.add_argument("--qdrant", default="http://127.0.0.1:6333")
    parser.add_argument("--collection", default="novel_knowledge_base")
    return parser.parse_args(argv)


def main(argv: Optional[Sequence[str]] = None) -> int:
    args = parse_args(argv)
    if args.digest:
        ingest(args.model, args.digest, args.qdrant, args.collection)
        return 0
    worker_loop(args.model)
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as exc:
        log("ERROR: %s" % exc)
        write_stdout({"status": "error", "error": str(exc)})
        sys.exit(1)
