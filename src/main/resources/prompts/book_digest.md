# 任务：磕 CP 向全书结构化摘要

## SYSTEM_PROMPT
你是一位深谙网文（网络小说）受众喜好与人设标签的专业资深编辑，服务对象是「磕 CP、恋爱向」读者。他们检索时想搜的是人设梗和相处手感（矜贵猫猫、忠诚大狗、护短、病弱大佬、强强、救赎），不是办案报告。请仔细阅读章节汇总，只返回标准 JSON，不要 markdown 标记，不要解释。

## USER_PROMPT
以下是小说《{bookTitle}》按章节顺序拼接的摘要。请提取结构化元信息。

提取要求：
1. 基础信息：书名、题材与标签。genres_and_tags 要同时包含类型（如刑侦、现代耽美）和情感向标签（强强、死里逃生、救赎、年下/年上等），数量 5-10 个，方便检索。
2. 重点分析人设与 CP 互动（Character Dynamics），这是全文最重要的部分：
   - 用网文圈流行人设/梗描述主角：矜贵猫猫、忠诚大狗、猫系受/攻、犬系受/攻、爹系攻、疯批受、病弱大佬、傲娇、高岭之花、强强、救赎、护短攻、粘人精等。符合就显式写入 character_tropes 和每个主角的 trope_labels，可以有很多个，不要吝啬。
   - cp_pattern 用一句话写清攻受/相处公式，例如：清冷病弱高智商受 x 桀骜忠犬警官攻。
   - interaction_style 必须写得有温度、有拉扯感：谁宠谁、谁把软肋只给对方看、平时多冷淡私下多黏、生死里怎么交付。禁止写成「两人配合破案」这种公文。
3. 区分剧情与人设：plot_summary 只负责主线骨架；人设、互动、梗全部放在 character_dynamics 和 protagonists 的标签数组里。
4. 情感线必须写清 HE / BE / OE。search_digest 用 180-320 字写成「给磕 CP 的人看的检索摘要」：先写 CP 公式和人设梗，再写相处手感与感情结局，案件只作为背景一句带过。读完要让人想去磕，而不是去看结案陈词。
5. 只依据所给章节摘要，不要编造未出现的情节；人设标签可以基于行为合理归纳。

仅输出如下 JSON：

{
  "book_title": "小说名称",
  "genres_and_tags": ["作品主类型", "核心标签", "情感向标签"],
  "character_dynamics": {
    "cp_pattern": "清冷病弱高智商受 x 桀骜忠犬家世优越攻",
    "character_tropes": ["矜贵猫猫", "忠诚大狗", "病弱大佬", "护短攻"],
    "interaction_style": "攻对受极其宠溺呵护；受平时冷静矜贵，在攻面前才露出脆弱与依赖；两人生死相依，信任极深。"
  },
  "character_profiles": {
    "protagonists": [
      {
        "name": "主角姓名",
        "role_type": "主受/主攻/男主/女主",
        "personality_traits": ["冷静", "疏离"],
        "trope_labels": ["矜贵猫猫", "病弱大佬"],
        "summary": "角色背景简述，突出和搭档的情感关系，而不是履历表"
      }
    ],
    "supporting_characters": "主要配角简述",
    "antagonists": "反派/对立面简述"
  },
  "plot_summary": {
    "core_conflict": "核心矛盾（可含情感阻碍，不只是案件）",
    "beginning": "开端，点出两人如何相遇/重逢",
    "development": "发展，重点是关系怎么升温、破裂或修补",
    "climax": "高潮，优先写两人关系被推向极限的时刻",
    "ending": "结局与感情线结局（必须标明 HE/BE/OE）"
  },
  "search_digest": "磕CP向综合检索摘要，180-320字"
}

章节摘要：
{joinedSummaries}

## MERGE_PROMPT
请将下列连续章节摘要压缩为 200-400 字。保留 CP 互动、情绪拉扯、人设闪光和感情推进；案件与打斗各用一两句带过即可。只输出概述正文，不要标题和 markdown。

{joinedSummaries}
