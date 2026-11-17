"""
生成压测数据到独立的 bookshell_perf 库（不会改动 bookshell）。

用法：
    python generate_data.py                       # 默认 10 万书 / 1 万用户 / ~100 万标签关系 / ~50 万互动
    python generate_data.py --books 20000 --users 2000   # 先小规模试跑

流程：复制 bookshell 的表结构和真实标签 -> 按长尾分布生成 TSV -> LOAD DATA 批量导入。
"""
import argparse
import math
import os
import random
import time
from datetime import datetime, timedelta

import pymysql

TITLE_HEADS = list("寒夜星河长风烬雪孤城白鹿青山故梦残阳浮生明月深海迷雾烈火春山沉舟归途镜花暗涌")
TITLE_HEADS += ["万古", "九州", "长安", "江湖", "天下", "人间", "山河", "银河", "末日", "无尽", "永夜", "千秋"]
TITLE_TAILS = ["歌", "录", "传", "记", "行", "志", "劫", "令", "谣", "书", "赋", "诀", "梦", "局", "途", "灯",
               "之巅", "未眠", "有信", "如故", "成灰", "不渡", "长明", "照影", "之下", "之外", "旧事", "遗卷",
               "囚笼", "共谋", "终章", "回响", "迷局", "边境", "尽头", "来信", "无声", "燃烧", "失控", "坠落"]
SURNAMES = list("沈顾陆谢江林苏叶萧温秦裴周楚韩宋唐白言傅程许季贺晏")
GIVEN = list("砚辞川舟遥寒宁晚昭渊野澈眠然屿迟衍初鹤临深清歌离墨尘")
PEN_PREFIX = ["", "", "", "一只", "不是", "风吹", "南山", "北海", "半夏", "无事", "长夜", "青灯"]
PEN_SUFFIX = ["", "", "君", "子", "酱", "大人", "居士", "先生", "不语", "未央", "成雪", "也"]
PLACES = ["边境小城", "皇城深宫", "末世废土", "星际舰队", "江湖门派", "豪门世家", "刑侦支队", "古老学院", "海上孤岛", "地下拍卖场"]
THINGS = ["一桩旧案", "一纸婚约", "一枚戒指", "一场大火", "一封遗书", "一段失落的记忆", "一份绝密档案", "一把古剑"]
SENTENCES = [
    "{a}在{place}醒来时，发现自己卷入了{thing}。",
    "所有人都以为{a}早已死去，直到{b}在{place}再次见到他。",
    "{a}与{b}本是宿敌，却不得不为了{thing}联手。",
    "随着{thing}浮出水面，{place}的平静被彻底打破。",
    "{b}一步步逼近真相，却发现幕后之人竟是{a}。",
    "这是一个关于成长、背叛与救赎的故事。",
    "他们一路走来，从互相试探到生死相托。",
    "当谜底揭开，{a}终于明白自己真正想守护的是什么。",
    "{place}风云再起，{a}决定不再退让。",
    "前期日常轻松，后期剧情反转不断。",
]
COMMENTS = ["节奏很好，一口气看完", "感情线写得细腻", "前期有点慢，后面很精彩", "人设立得住，强推",
            "结局意难平", "剧情有点拖沓", "文笔一般但设定新颖", "避雷，中后期崩了", "群像写得好", "甜度刚好",
            "虐得我睡不着", "逻辑硬伤有点多", "反转惊艳", "适合书荒时看", "主角成长线很扎实", None]


def zipf_cum_weights(n, s):
    cum, total = [], 0.0
    for rank in range(1, n + 1):
        total += 1.0 / (rank ** s)
        cum.append(total)
    return cum


def lognormal_count(rng, mean, sigma, low, high):
    mu = math.log(mean) - sigma * sigma / 2
    return max(low, min(high, int(rng.lognormvariate(mu, sigma))))


def rand_time(rng, start, span_seconds):
    return (start + timedelta(seconds=rng.randint(0, span_seconds))).strftime("%Y-%m-%d %H:%M:%S")


def person_name(rng):
    return rng.choice(SURNAMES) + rng.choice(GIVEN) + (rng.choice(GIVEN) if rng.random() < 0.4 else "")


def gen_description(rng):
    a, b = person_name(rng), person_name(rng)
    parts, length = [], 0
    target = rng.randint(100, 300)
    while length < target:
        s = rng.choice(SENTENCES).format(a=a, b=b, place=rng.choice(PLACES), thing=rng.choice(THINGS))
        parts.append(s)
        length += len(s)
    return "".join(parts)


def tsv(value):
    if value is None:
        return r"\N"
    return str(value).replace("\\", "").replace("\t", " ").replace("\n", " ")


def write_rows(path, rows):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        for row in rows:
            f.write("\t".join(tsv(v) for v in row))
            f.write("\n")


def connect(args, db=None):
    return pymysql.connect(host=args.host, port=args.port, user=args.user, password=args.password,
                           database=db, charset="utf8mb4", local_infile=True, autocommit=True)


def prepare_schema(args):
    tables = ["user_info", "tag", "book_info", "book_tag_relation", "user_book_interaction"]
    conn = connect(args)
    with conn.cursor() as cur:
        cur.execute(f"DROP DATABASE IF EXISTS `{args.target}`")
        cur.execute(f"CREATE DATABASE `{args.target}` DEFAULT CHARACTER SET utf8mb4")
        for t in tables:
            cur.execute(f"CREATE TABLE `{args.target}`.`{t}` LIKE `{args.source}`.`{t}`")
        cur.execute(f"INSERT INTO `{args.target}`.tag SELECT * FROM `{args.source}`.tag")
        cur.execute(f"SELECT id FROM `{args.target}`.tag WHERE status = 1 ORDER BY id")
        tag_ids = [row[0] for row in cur.fetchall()]
    conn.close()
    return tag_ids


def generate(args, tag_ids, out_dir):
    rng = random.Random(args.seed)
    now = datetime.now()
    start = now - timedelta(days=730)
    span = 730 * 24 * 3600

    # 用户：活跃度长尾，少数人贡献大量行为
    users = []
    for uid in range(1, args.users + 1):
        users.append((uid, f"perf_user_{uid:06d}", person_name(rng), f"139{uid:08d}", "$perf$not-a-real-hash",
                      None, 1, 0, None, rand_time(rng, start, span), rand_time(rng, start, span)))
    write_rows(os.path.join(out_dir, "user_info.tsv"), users)
    user_ids = list(range(1, args.users + 1))
    rng.shuffle(user_ids)
    user_cum = zipf_cum_weights(len(user_ids), 0.8)

    # 标签热度长尾：打乱后按 Zipf 分配，少数标签覆盖大量书
    hot_tags = tag_ids[:]
    rng.shuffle(hot_tags)
    tag_cum = zipf_cum_weights(len(hot_tags), 1.1)

    pen_names = []
    seen_pen = set()
    while len(pen_names) < max(1000, args.books // 5):
        name = rng.choice(PEN_PREFIX) + person_name(rng) + rng.choice(PEN_SUFFIX)
        if name not in seen_pen:
            seen_pen.add(name)
            pen_names.append(name)
    author_cum = zipf_cum_weights(len(pen_names), 0.9)

    books, relations, interactions = [], [], []
    seen_title = set()
    rel_id = inter_id = 0
    for book_id in range(1, args.books + 1):
        while True:
            title = rng.choice(TITLE_HEADS) + rng.choice(TITLE_TAILS)
            if rng.random() < 0.5:
                title = rng.choice(TITLE_HEADS) + title
            author = rng.choices(pen_names, cum_weights=author_cum)[0]
            if (title, author) not in seen_title:
                seen_title.add((title, author))
                break

        # 这本书“真实”的标签集合，投票只会落在这些标签上
        true_tags = []
        tag_target = rng.randint(3, 8)
        while len(true_tags) < tag_target:
            t = rng.choices(hot_tags, cum_weights=tag_cum)[0]
            if t not in true_tags:
                true_tags.append(t)
        tag_cum_in_book = zipf_cum_weights(len(true_tags), 1.0)

        n_votes = lognormal_count(rng, args.votes_per_book, 1.0, 1, 3000)
        seen_vote = set()
        for _ in range(n_votes * 2):
            if len(seen_vote) >= n_votes:
                break
            uid = rng.choices(user_ids, cum_weights=user_cum)[0]
            tid = rng.choices(true_tags, cum_weights=tag_cum_in_book)[0]
            if (uid, tid) in seen_vote:
                continue
            seen_vote.add((uid, tid))
            rel_id += 1
            ts = rand_time(rng, start, span)
            relations.append((rel_id, uid, book_id, tid, 1 if rng.random() > 0.02 else 0, ts, ts))

        recommend_p = rng.betavariate(5, 2)
        n_inter = lognormal_count(rng, args.interactions_per_book, 1.1, 0, min(2000, args.users))
        seen_user = set()
        recommend_count = 0
        for _ in range(n_inter * 2):
            if len(seen_user) >= n_inter:
                break
            uid = rng.choices(user_ids, cum_weights=user_cum)[0]
            if uid in seen_user:
                continue
            seen_user.add(uid)
            inter_id += 1
            rec = 1 if rng.random() < recommend_p else 0
            recommend_count += rec
            status = rng.choices([0, 1, 2, 3], weights=[20, 20, 45, 15])[0]
            comment = rng.choice(COMMENTS) if rng.random() < 0.4 else None
            ts = rand_time(rng, start, span)
            interactions.append((inter_id, uid, book_id, status, rec, comment, ts, ts, 1))

        rating_count = len(seen_user)
        avg_score = round(min(9.9, max(1.0, recommend_p * 10 + rng.uniform(-1, 1))), 1) if rating_count else 0.0
        view_count = rating_count * rng.randint(20, 200) + rng.randint(0, 500)
        create_ts = rand_time(rng, start, span)
        books.append((book_id, title, None, author, gen_description(rng), None, 1, rng.choice([0, 1]),
                      avg_score, rating_count, view_count, recommend_count,
                      rng.choices(user_ids, cum_weights=user_cum)[0], create_ts, create_ts))

        if book_id % 10000 == 0:
            print(f"  已生成 {book_id}/{args.books} 本书，关系 {len(relations)}，互动 {len(interactions)}")

    write_rows(os.path.join(out_dir, "book_info.tsv"), books)
    write_rows(os.path.join(out_dir, "book_tag_relation.tsv"), relations)
    write_rows(os.path.join(out_dir, "user_book_interaction.tsv"), interactions)
    return {"user_info": len(users), "book_info": len(books),
            "book_tag_relation": len(relations), "user_book_interaction": len(interactions)}


def load(args, out_dir):
    columns = {
        "user_info": "id,user_name,nick_name,phone_number,password,avatar_url,status,type,description,create_time,update_time",
        "book_info": "id,title,cover_url,author,description,source_url,status,finish_statue,avg_score,rating_count,"
                     "view_count,recommend_count,uploader,create_time,update_time",
        "book_tag_relation": "id,user_id,book_id,tag_id,status,create_time,update_time",
        "user_book_interaction": "id,user_id,book_id,reading_status,is_recommended,one_sentence_comment,"
                                 "create_time,update_time,status",
    }
    conn = connect(args, args.target)
    with conn.cursor() as cur:
        cur.execute("SET unique_checks = 0")
        cur.execute("SET foreign_key_checks = 0")
        for table, cols in columns.items():
            path = os.path.abspath(os.path.join(out_dir, f"{table}.tsv")).replace("\\", "/")
            t0 = time.time()
            cur.execute(
                f"LOAD DATA LOCAL INFILE '{path}' INTO TABLE `{table}` CHARACTER SET utf8mb4 "
                f"FIELDS TERMINATED BY '\\t' LINES TERMINATED BY '\\n' ({cols})"
            )
            print(f"  导入 {table}: {cur.rowcount} 行，耗时 {time.time() - t0:.1f}s")
        cur.execute(
            "UPDATE tag t LEFT JOIN (SELECT tag_id, COUNT(*) c FROM book_tag_relation WHERE status = 1 GROUP BY tag_id) r "
            "ON r.tag_id = t.id SET t.use_count = IFNULL(r.c, 0)"
        )
        cur.execute("ANALYZE TABLE book_info, book_tag_relation, user_book_interaction, user_info, tag")
        cur.fetchall()
    conn.close()


def main():
    parser = argparse.ArgumentParser(description="生成压测数据")
    parser.add_argument("--host", default="localhost")
    parser.add_argument("--port", type=int, default=3306)
    parser.add_argument("--user", default="root")
    parser.add_argument("--password", default=os.environ.get("MYSQL_PWD", "123456"))
    parser.add_argument("--source", default="bookshell", help="复制表结构和标签的源库")
    parser.add_argument("--target", default="bookshell_perf", help="压测库，会被删除重建")
    parser.add_argument("--books", type=int, default=100000)
    parser.add_argument("--users", type=int, default=10000)
    parser.add_argument("--votes-per-book", type=float, default=10.0, help="每本书平均标签投票数")
    parser.add_argument("--interactions-per-book", type=float, default=5.0, help="每本书平均互动数")
    parser.add_argument("--seed", type=int, default=42)
    parser.add_argument("--out", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), "out"))
    args = parser.parse_args()

    if args.target == args.source:
        raise SystemExit("target 不能和 source 相同，避免覆盖业务库")
    os.makedirs(args.out, exist_ok=True)

    t0 = time.time()
    print(f"[1/3] 在 {args.target} 中复制 {args.source} 的表结构和标签")
    tag_ids = prepare_schema(args)
    print(f"  标签数: {len(tag_ids)}")

    print("[2/3] 生成数据文件")
    counts = generate(args, tag_ids, args.out)
    print(f"  {counts}，耗时 {time.time() - t0:.1f}s")

    print("[3/3] LOAD DATA 导入")
    load(args, args.out)
    print(f"完成，总耗时 {time.time() - t0:.1f}s")


if __name__ == "__main__":
    main()
