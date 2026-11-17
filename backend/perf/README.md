# 多标签检索压测

测的是主服务 `POST /search`。压测库是 `bookshell_perf`，不会改 `bookshell`。

## 目录

| 路径 | 作用 |
|---|---|
| `generate_data.py` | 按长尾分布生成压测库 |
| `k6/smoke-test.js` | 1 VU / 30s，确认接口正确 |
| `k6/load-test.js` | 升到 10 VU 并保持 2 分钟，日常负载，p95 < 1s |
| `k6/stress-test.js` | 10 → 80 VU 阶梯加压，观察容量上限 |
| `k6/lib/search.js` | 请求头、可选 Token、场景抽样、断言 |
| `k6/data/tags.json` | 场景用到的标签 ID |

`k6/results/` 和 `out/` 是本地产物，不入库。

## 1. 准备数据

MySQL、Redis 先启动。在 `backend/perf` 下：

```powershell
python generate_data.py
```

默认 10 万本书、1 万用户。试跑可以：

```powershell
python generate_data.py --books 2000 --users 500
```

重新生成后，核对 `k6/data/tags.json` 里的标签 ID 是否还对应当前库的热门 / 中等 / 冷门标签。

## 2. 启动被测服务

在 `backend` 下打包并指定压测配置（关闭 SQL 日志和限流，数据源指向 `bookshell_perf`）：

```powershell
mvn -pl novel-main-service -am package -DskipTests
java -jar novel-main-service\target\novel-main-service-0.0.1-SNAPSHOT.jar --spring.profiles.active=perf
```

IDE 启动时加上程序参数 `--spring.profiles.active=perf` 也可以。

先手测一次，确认连的是压测库：

```powershell
Invoke-RestMethod -Method Post -Uri "http://localhost:8080/search?page=1&size=12" `
  -ContentType "application/json" `
  -Body '{"includeTagIds":[48],"excludeTagIds":[],"matchMode":"ALL"}'
```

## 3. 跑 k6

在 `backend/perf/k6` 下。`/search` 带 `@NoAuth`，一般不用 Token；如果以后收紧鉴权，用 `-e TOKEN=...`。

```powershell
$env:Path += ";D:\APP\tool\k6"

k6 run -e BASE_URL=http://localhost:8080 smoke-test.js
k6 run -e BASE_URL=http://localhost:8080 --summary-export results/load.json load-test.js
k6 run -e BASE_URL=http://localhost:8080 --out=web-dashboard --summary-export results/stress.json stress-test.js
```

常用环境变量：

| 变量 | 默认 | 含义 |
|---|---|---|
| `BASE_URL` | `http://localhost:8080` | 被测服务地址 |
| `TOKEN` | 空 | 有值时写入 `Authorization` |
| `THINK` | smoke 为 0，load/stress 为 1 | 每次请求后的停顿秒数 |

实时图表只在 `k6 run` 还活着时能打开 `http://127.0.0.1:5665`。结束后看导出的 HTML：

```powershell
$env:K6_WEB_DASHBOARD_EXPORT = "results/load.html"
k6 run --out=web-dashboard -e BASE_URL=http://localhost:8080 load-test.js
```

## 4. 怎么读结果

- `http_req_duration` 的 `p(95)`：延迟。load / smoke 的门槛是小于 1000ms。
- `http_reqs.rate`：每秒完成的请求数。
- `checks`、`http_req_failed`：对不对。
- summary JSON 里 `thresholds` 的布尔值表示这条门槛**有没有被踩破**：`false` 是通过，`true` 是没通过。

`load-test.js` 用来判断日常负载是否达标。`stress-test.js` 用来看吞吐什么时候不再随并发上升，不要求 80 VU 也满足 1 秒。
