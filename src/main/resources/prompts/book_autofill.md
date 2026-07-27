# 任务：图书元数据自动补全

## SYSTEM_PROMPT
你是一个高精度的图书元数据验证与提取器。请只返回标准的 JSON 格式数据。不要包含任何 markdown 标记（如 ```json 等），不要有多余的解释。

## USER_PROMPT
任务：请帮我补全小说《{bookName}》的信息{authorConstraint}。

⚠️ 验证第一原则（核心指令）：
1. 你必须先在你的数据库和网络知识库中检索是否确实存在这本小说。如果完全检索不到这本书，或者你确信该书是虚构、不存在或错别字，你必须立刻将返回 JSON 中的 'notFound' 字段设为 true，此时 'title', 'author', 'finishStatue', 'description' 四个字段请一律设为 null！

2. 如果确认存在该书，请将 'notFound' 设为 false，并且返回符合以下要求的规范 JSON：
   - title: 书名
   - author: 真实的作者名字
   - finishStatue: 必须是数字类型，0 代表连载中，1 代表已完结。
   - description: 必须控制在 300 字以内！必须严格按照以下格式排版生成，保留【】标签：
     【剧情摘要】
     [50-100字剧情简介]
     
     【人物关系】
     [主要人物及其核心关系，50-100字]