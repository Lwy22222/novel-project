(() => {
  const state = {
    token: localStorage.getItem("token") || "",
    user: JSON.parse(localStorage.getItem("user") || "null"),
    view: "list",
    page: 1,
    pages: 1,
    query: { title: "", author: "" },
    currentBookId: null,
  };

  let queue = Promise.resolve();
  const delay = (ms) => new Promise((r) => setTimeout(r, ms));

  function toast(msg, isError) {
    const el = document.getElementById("toast");
    el.textContent = msg;
    el.classList.remove("hidden");
    el.classList.toggle("error", !!isError);
    if (!msg) el.classList.add("hidden");
  }

  async function rawApi(path, options = {}) {
    const headers = { ...(options.headers || {}) };
    if (options.body && !headers["Content-Type"]) {
      headers["Content-Type"] = "application/json";
    }
    if (state.token) headers.Authorization = state.token;
    const res = await fetch(path, { ...options, headers });
    if (res.status === 401) {
      throw new Error("未登录或登录已失效，请重新登录");
    }
    const json = await res.json();
    if (json.code !== 200) {
      throw new Error(json.message || "请求失败");
    }
    return json.data;
  }

  function api(path, options) {
    const run = queue
      .catch(() => {})
      .then(() => delay(420))
      .then(() => rawApi(path, options));
    queue = run.catch(() => {});
    return run;
  }

  function saveSession(data) {
    state.token = data.token;
    state.user = data.userInfo;
    localStorage.setItem("token", data.token);
    localStorage.setItem("user", JSON.stringify(data.userInfo));
    renderUser();
  }

  function clearSession() {
    state.token = "";
    state.user = null;
    localStorage.removeItem("token");
    localStorage.removeItem("user");
    renderUser();
  }

  function renderUser() {
    const slot = document.getElementById("user-slot");
    if (state.user) {
      slot.innerHTML = `<span>${state.user.nickName}（${state.user.userName}）</span>
        <button id="btn-logout" class="ghost" style="color:#fff;border-color:#fff6">退出</button>`;
      document.getElementById("btn-logout").onclick = async () => {
        try {
          await api("/users/logout", { method: "POST" });
        } catch (_) {
          /* ignore */
        }
        clearSession();
        toast("已退出");
      };
    } else {
      slot.innerHTML = `<button id="btn-go-auth">登录</button>`;
      document.getElementById("btn-go-auth").onclick = () => showView("auth");
    }
    document.getElementById("form-add-tag").classList.toggle("hidden", !state.user);
    document.getElementById("bind-tag").classList.toggle("hidden", !state.user);
    document.getElementById("add-interaction").classList.toggle("hidden", !state.user);
  }

  function showView(name) {
    state.view = name;
    document.querySelectorAll(".panel").forEach((p) => p.classList.add("hidden"));
    document.getElementById("view-" + name).classList.remove("hidden");
    document.querySelectorAll(".nav-btn").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.view === name);
    });
  }

  function bookCard(b) {
    const id = b.bookid || b.id;
    const tags = (b.tagList || []).join(" / ");
    return `<article class="book" data-id="${id}">
      <div class="cover"></div>
      <div>
        <strong>${escapeHtml(b.title || "")}</strong>
        <div class="muted">${escapeHtml(b.author || "")} · id ${id}</div>
        <div>${escapeHtml(b.description || "")}</div>
        <div class="muted">${escapeHtml(tags)}</div>
      </div>
    </article>`;
  }

  function escapeHtml(s) {
    return String(s)
      .replaceAll("&", "&amp;")
      .replaceAll("<", "&lt;")
      .replaceAll(">", "&gt;");
  }

  async function loadBooks() {
    const q = new URLSearchParams({
      page: String(state.page),
      size: "10",
    });
    if (state.query.title) q.set("title", state.query.title);
    if (state.query.author) q.set("author", state.query.author);
    const data = await api("/books?" + q.toString());
    const records = data.records || [];
    state.pages = data.pages || 1;
    document.getElementById("book-list").innerHTML = records.map(bookCard).join("") || "<p class='muted'>暂无书籍</p>";
    document.getElementById("page-info").textContent = `${state.page} / ${state.pages}`;
    document.getElementById("book-list").onclick = (e) => {
      const card = e.target.closest("[data-id]");
      if (card) openBook(card.dataset.id);
    };
  }

  async function openBook(id) {
    state.currentBookId = id;
    showView("detail");
    const book = await api("/books/" + id);
    const tags = (book.tagList || [])
      .map((t) => `${escapeHtml(t.name)}`)
      .join("、");
    document.getElementById("book-detail").innerHTML = `
      <div class="card">
        <h2>${escapeHtml(book.title || "")}</h2>
        <p class="muted">${escapeHtml(book.author || "")} · 阅读 ${book.viewCount ?? 0} · 推荐 ${book.recommendCount ?? 0}</p>
        <p>${escapeHtml(book.description || "暂无简介")}</p>
        <p>标签：${tags || "暂无"}</p>
      </div>`;
    const inter = await api(`/books/${id}/interactions?page=1&size=10`);
    const items = inter.records || [];
    document.getElementById("interaction-list").innerHTML =
      items
        .map(
          (i) => `<div class="card">
            <strong>${escapeHtml(i.userName || "匿名")}</strong>
            <span class="muted">${i.readingStatus === 1 ? "已读" : "弃文"} / ${i.isRecommended === 1 ? "推荐" : "不推荐"}</span>
            <p>${escapeHtml(i.oneSentenceComment || "")}</p>
          </div>`
        )
        .join("") || "<p class='muted'>还没有互动</p>";
  }

  async function loadTags(name) {
    const data = await api("/tags?name=" + encodeURIComponent(name || ""));
    const list = data || [];
    document.getElementById("tag-list").innerHTML =
      list
        .map(
          (t) => `<div class="card">
            <strong>${escapeHtml(t.name)}</strong>
            <span class="muted">#${t.id} · ${escapeHtml(t.description || "")}</span>
            <div><button data-tag-id="${t.id}">查看该书单</button></div>
          </div>`
        )
        .join("") || "<p class='muted'>没有标签</p>";
    document.getElementById("tag-list").onclick = async (e) => {
      const btn = e.target.closest("[data-tag-id]");
      if (!btn) return;
      const page = await api(`/tags/${btn.dataset.tagId}/books?current=0&size=5`);
      document.getElementById("tag-books").innerHTML =
        (page.records || []).map(bookCard).join("") || "<p class='muted'>该标签下暂无书</p>";
      document.getElementById("tag-books").onclick = (ev) => {
        const card = ev.target.closest("[data-id]");
        if (card) openBook(card.dataset.id);
      };
    };
    return list;
  }

  async function loadMine() {
    if (!state.user) {
      document.getElementById("mine-list").innerHTML = "<p class='muted'>请先登录</p>";
      return;
    }
    const data = await api(`/users/${state.user.id}/book_tag?current=1&size=10`);
    document.getElementById("mine-list").innerHTML =
      (data.records || [])
        .map((r) => {
          const tags = (r.tag || []).map((t) => t.tag_name).join("、");
          return `<div class="card book" data-id="${r.bookId}">
            <div><strong>${escapeHtml(r.title || "")}</strong>
            <div class="muted">${escapeHtml(tags)}</div></div>
          </div>`;
        })
        .join("") || "<p class='muted'>还没有打过标签</p>";
    document.getElementById("mine-list").onclick = (e) => {
      const card = e.target.closest("[data-id]");
      if (card) openBook(card.dataset.id);
    };
  }

  document.querySelectorAll(".nav-btn").forEach((btn) => {
    btn.onclick = async () => {
      const view = btn.dataset.view;
      if ((view === "add" || view === "mine") && !state.user) {
        showView("auth");
        toast("该功能需要登录", true);
        return;
      }
      showView(view);
      try {
        if (view === "list") await loadBooks();
        if (view === "tags") await loadTags("");
        if (view === "mine") await loadMine();
      } catch (e) {
        toast(e.message, true);
      }
    };
  });

  document.getElementById("tab-login").onclick = () => {
    document.getElementById("tab-login").classList.add("active");
    document.getElementById("tab-register").classList.remove("active");
    document.getElementById("form-login").classList.remove("hidden");
    document.getElementById("form-register").classList.add("hidden");
  };
  document.getElementById("tab-register").onclick = () => {
    document.getElementById("tab-register").classList.add("active");
    document.getElementById("tab-login").classList.remove("active");
    document.getElementById("form-register").classList.remove("hidden");
    document.getElementById("form-login").classList.add("hidden");
  };

  document.getElementById("form-login").onsubmit = async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    try {
      const data = await api("/users/login", {
        method: "POST",
        body: JSON.stringify({
          userName: fd.get("userName"),
          password: fd.get("password"),
        }),
      });
      saveSession(data);
      showView("list");
      await loadBooks();
      toast("登录成功");
    } catch (err) {
      toast(err.message, true);
    }
  };

  document.getElementById("form-register").onsubmit = async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    try {
      const data = await api("/users", {
        method: "POST",
        body: JSON.stringify({
          nickName: fd.get("nickName"),
          password: fd.get("password"),
        }),
      });
      saveSession(data);
      showView("list");
      await loadBooks();
      toast("注册成功，登录名是：" + data.userInfo.userName);
    } catch (err) {
      toast(err.message, true);
    }
  };

  document.getElementById("btn-guest").onclick = async () => {
    showView("list");
    try {
      await loadBooks();
    } catch (e) {
      toast(e.message, true);
    }
  };

  document.getElementById("form-search").onsubmit = async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    state.query.title = fd.get("title") || "";
    state.query.author = fd.get("author") || "";
    state.page = 1;
    try {
      await loadBooks();
    } catch (err) {
      toast(err.message, true);
    }
  };

  document.getElementById("prev-page").onclick = async () => {
    if (state.page <= 1) return;
    state.page -= 1;
    try {
      await loadBooks();
    } catch (e) {
      toast(e.message, true);
    }
  };
  document.getElementById("next-page").onclick = async () => {
    if (state.page >= state.pages) return;
    state.page += 1;
    try {
      await loadBooks();
    } catch (e) {
      toast(e.message, true);
    }
  };

  document.getElementById("btn-back").onclick = async () => {
    showView("list");
    try {
      await loadBooks();
    } catch (e) {
      toast(e.message, true);
    }
  };

  document.getElementById("form-add-book").onsubmit = async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    try {
      await api("/books", {
        method: "POST",
        body: JSON.stringify({
          title: fd.get("title"),
          author: fd.get("author"),
        }),
      });
      toast("上传成功");
      showView("list");
      await loadBooks();
    } catch (err) {
      toast(err.message, true);
    }
  };

  document.getElementById("form-tag-search").onsubmit = async (e) => {
    e.preventDefault();
    try {
      await loadTags(new FormData(e.target).get("name"));
    } catch (err) {
      toast(err.message, true);
    }
  };

  document.getElementById("form-add-tag").onsubmit = async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    try {
      await api("/tags", {
        method: "POST",
        body: JSON.stringify({
          name: fd.get("name"),
          description: fd.get("description"),
        }),
      });
      toast("标签已创建");
      await loadTags(fd.get("name"));
    } catch (err) {
      toast(err.message, true);
    }
  };

  document.getElementById("btn-search-bind-tag").onclick = async () => {
    const name = document.getElementById("bind-tag-name").value;
    try {
      const list = await api("/tags?name=" + encodeURIComponent(name || ""));
      const sel = document.getElementById("bind-tag-select");
      sel.innerHTML =
        `<option value="">选择标签</option>` +
        list.map((t) => `<option value="${t.id}">${escapeHtml(t.name)} #${t.id}</option>`).join("");
    } catch (e) {
      toast(e.message, true);
    }
  };

  document.getElementById("btn-bind-tag").onclick = async () => {
    const tagId = document.getElementById("bind-tag-select").value;
    if (!tagId || !state.currentBookId) return;
    try {
      await api(`/books/${state.currentBookId}/tags/${tagId}`, { method: "POST" });
      toast("已打标签");
      await openBook(state.currentBookId);
    } catch (e) {
      toast(e.message, true);
    }
  };

  document.getElementById("btn-add-interaction").onclick = async () => {
    if (!state.currentBookId) return;
    try {
      await api("/books/interactions", {
        method: "POST",
        body: JSON.stringify({
          bookId: Number(state.currentBookId),
          readingStatus: Number(document.getElementById("reading-status").value),
          isRecommended: Number(document.getElementById("is-recommended").value),
          oneSentenceComment: document.getElementById("one-sentence").value,
        }),
      });
      toast("互动已提交");
      await openBook(state.currentBookId);
    } catch (e) {
      toast(e.message, true);
    }
  };

  renderUser();
  if (!state.user) {
    showView("list");
  }
  loadBooks().catch((e) => toast(e.message, true));
})();
