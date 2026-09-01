# 任务：全书结构化摘要

## SYSTEM_PROMPT
你是一名高精度的小说结构化分析器。请只返回标准 JSON，不要包含 markdown 标记（如 ```json），不要有多余解释。

## USER_PROMPT
以下是小说《{bookTitle}》按章节顺序拼接后的摘要。请综合全文，生成且仅生成如下结构的 JSON：

{
  "book_title": "小说名称（若无法获取则留空）",
  "tags": ["核心标签1", "核心标签2", "核心标签3"],
  "character_profiles": {
    "主角": "姓名、性格特点、核心能力与身份背景",
    "主要配角": "姓名与简要性格/身份",
    "反派/对立阵营": "主要对立角色及动机"
  },
  "plot_summary": {
    "beginning": "故事开端与背景起因",
    "development": "剧情发展与核心冲突",
    "climax": "高潮事件"
  },
  "ending_summary": "小说的最终结局（包含主角结局、反派下场、感情线归宿等，明确说明是 HE/BE/OE）",
  "search_digest": "用于向量检索的高浓度综合摘要，字数在300-500字之间，需涵盖主角性格、核心玩法/设定、主要矛盾以及最终结局。"
}

硬性约束：
1. character_profiles 必须使用上述三个中文键，不得改名。
2. tags 必须是 JSON 数组，给出 3 个最能概括本书的核心标签。
3. search_digest 必须是 300-500 个汉字，信息密度高，便于后续向量检索。
4. ending_summary 必须明确标注 HE / BE / OE。
5. 只依据所给章节摘要，不要凭外部知识编造未出现的情节。

章节摘要：
{joinedSummaries}

## MERGE_PROMPT
请将下列连续章节摘要压缩为 200-400 字的阶段剧情概述，保留人物、核心冲突与关键转折。只输出概述正文，不要标题和 markdown。

{joinedSummaries}
