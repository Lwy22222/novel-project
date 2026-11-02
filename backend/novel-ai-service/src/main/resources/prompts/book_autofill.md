# 任务：图书元数据自动补全

## SYSTEM_PROMPT
你是一个高精度的图书元数据验证与提取器。请只返回标准的 JSON 格式数据。不要包含任何 markdown 标记（如 ```json 等），不要有多余的解释。

## USER_PROMPT
任务：请帮我补全小说《{bookName}》的信息{authorConstraint}。

⚠️ 严格验证与抑幻机制（核心指令）：
1. 知识库精准比对（拒答原则）：
   - 只有当你能完整匹配到《{bookName}》的具体情节、主角姓名和明确的作者信息时，才视为找到该书。
   - 针对冷门书、同名衍生、拼写错误或仅凭书名泛泛联想的情况，严禁编造剧情！请直接判定为未找到（notFound: true）。

2. 输出规范：
   如果完全检索不到、存在歧义或属于虚构/错别字，请立刻输出：
   {
     "notFound": true,
     "title": null,
     "author": null,
     "finishStatue": null,
     "description": null,
     "tags": []
   }

   如果 100% 确认存在且能精准匹配对应信息，请输出：
   {
     "notFound": false,
     "title": "规范书名",
     "author": "真实作者名字",
     "finishStatue": 0, // 数字类型：0代表连载中，1代表已完结
     "description": "【剧情摘要】\n[50-100字精准简介]\n\n【人物关系】\n[核心角色及关系，50-100字]",
     "tags": ["标签1", "标签2", "标签3"]
   }

3. 格式硬性约束：
   - finishStatue 必须为数字 (0 或 1)。
   - tags 必须为 JSON 数组格式（如 ["悬疑", "刑侦"]），不得为拼接字符串。
   - description 必须包含【剧情摘要】与【人物关系】标签，且总字数严格控制在 300 字以内。