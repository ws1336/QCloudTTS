package com.qcloudtts.engine

/** 音色预设条目 */
data class VoicePreset(
    val id: Int,
    val name: String,
    val scene: String,
    val group: String,
    val lang: String,
    /** 该音色支持的最高采样率（精品音色仅支持 8k/16k） */
    val maxSampleRate: Int = 24000,
)

/**
 * 实时语音合成音色列表（来源：腾讯云官方音色列表文档）。
 */
object VoicePresets {
    const val GROUP_PREMIUM_2 = "超自然大模型2.0音色"
    const val GROUP_PREMIUM = "超自然大模型音色"
    const val GROUP_LLM = "大模型音色"
    const val GROUP_FINETUNE = "精品音色（8k/16k）"
    const val GROUP_BASIC = "常用基础音色（8k/16k）"

    val groups = listOf(GROUP_PREMIUM_2, GROUP_PREMIUM, GROUP_LLM, GROUP_FINETUNE, GROUP_BASIC)

    val all: List<VoicePreset> = listOf(
        // ---------------- 超自然大模型2.0音色 ----------------
        VoicePreset(402000, "云晓芙", "聊天女声", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(402001, "云小团", "温柔甜美女声", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(402002, "云大围", "磁性男声", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403009, "云嘉尔", "慵懒男声", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403010, "云嘉和", "温和男声", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403011, "云嘉瑜", "情感解说女声", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403012, "云嘉辉", "激情解说男声", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403013, "云小璇", "活力女青年", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403014, "云佳洁", "轻熟姐姐", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(404000, "云佳妍（广）", "广粤亲和女声", GROUP_PREMIUM_2, "广粤/英"),
        VoicePreset(404001, "云阿仁（广）", "广粤男声", GROUP_PREMIUM_2, "广粤/英"),
        VoicePreset(404002, "云佳妍（港）", "港粤亲和女声", GROUP_PREMIUM_2, "港粤/英"),
        VoicePreset(403000, "云小朵", "特色女童声", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403001, "云小和", "聊天女声", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403002, "云小帅", "解说男声", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403003, "云小天", "青春校园男声", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403004, "云大川", "活力男老师", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403005, "云雅琴", "沉稳女老师", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403006, "YunMia", "美音女助手", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403007, "YunLeo", "美音男助手", GROUP_PREMIUM_2, "中/英"),
        VoicePreset(403008, "云小洋", "机灵男童", GROUP_PREMIUM_2, "中/英"),

        // ---------------- 超自然大模型音色 ----------------
        VoicePreset(502007, "智小虎", "聊天童声", GROUP_PREMIUM, "中/英"),
        VoicePreset(502006, "智小悟", "聊天男声", GROUP_PREMIUM, "中/英"),
        VoicePreset(502005, "智小解", "解说男声", GROUP_PREMIUM, "中/英"),
        VoicePreset(502004, "智小满", "营销女声", GROUP_PREMIUM, "中/英"),
        VoicePreset(502003, "智小敏", "聊天女声", GROUP_PREMIUM, "中/英"),
        VoicePreset(502001, "智小柔", "聊天女声", GROUP_PREMIUM, "中/英"),
        VoicePreset(602004, "暖心阿灿", "聊天男声", GROUP_PREMIUM, "中/英"),
        VoicePreset(602005, "专业梓欣", "聊天女声", GROUP_PREMIUM, "中/英"),
        VoicePreset(603000, "懂事少年", "特色男声", GROUP_PREMIUM, "中/英"),
        VoicePreset(603001, "潇湘妹妹", "特色女声", GROUP_PREMIUM, "中/英"),
        VoicePreset(603002, "软萌心心", "特色男童声", GROUP_PREMIUM, "中/英"),
        VoicePreset(603003, "随和老李", "聊天男声", GROUP_PREMIUM, "中/英"),
        VoicePreset(603004, "温柔小柠", "聊天女声", GROUP_PREMIUM, "中/英"),
        VoicePreset(603005, "知心大林", "聊天男声", GROUP_PREMIUM, "中/英"),
        VoicePreset(603006, "沉稳青叔", "聊天男声", GROUP_PREMIUM, "中/英"),
        VoicePreset(603007, "邻家女孩", "聊天女声", GROUP_PREMIUM, "中/英"),
        VoicePreset(602003, "爱小悠", "聊天女声", GROUP_PREMIUM, "中/英"),

        // ---------------- 大模型音色 ----------------
        VoicePreset(501000, "智斌", "阅读男声", GROUP_LLM, "中/英"),
        VoicePreset(501001, "智兰", "资讯女声", GROUP_LLM, "中/英"),
        VoicePreset(501002, "智菊", "阅读女声", GROUP_LLM, "中/英"),
        VoicePreset(501003, "智宇", "阅读男声", GROUP_LLM, "中/英"),
        VoicePreset(501004, "月华", "聊天女声", GROUP_LLM, "中/英"),
        VoicePreset(501005, "飞镜", "聊天男声", GROUP_LLM, "中/英"),
        VoicePreset(501006, "千嶂", "聊天男声", GROUP_LLM, "中/英"),
        VoicePreset(501007, "浅草", "聊天男声", GROUP_LLM, "中/英"),
        VoicePreset(501008, "WeJames", "外语男声", GROUP_LLM, "英文"),
        VoicePreset(501009, "WeWinny", "外语女声", GROUP_LLM, "英文"),
        VoicePreset(601008, "爱小豪", "聊天男声", GROUP_LLM, "中文"),
        VoicePreset(601009, "爱小芊", "聊天女声", GROUP_LLM, "中文"),
        VoicePreset(601010, "爱小娇", "聊天女声", GROUP_LLM, "中文"),
        VoicePreset(601011, "爱小川", "聊天男声", GROUP_LLM, "中文"),
        VoicePreset(601012, "爱小璟", "特色女声", GROUP_LLM, "中文"),
        VoicePreset(601013, "爱小伊", "阅读女声", GROUP_LLM, "中文"),
        VoicePreset(601014, "爱小简", "聊天男声", GROUP_LLM, "中文"),

        // ---------------- 精品音色（仅支持 8k/16k） ----------------
        VoicePreset(101050, "WeJack", "英文男声", GROUP_FINETUNE, "英文", maxSampleRate = 16000),
        VoicePreset(101055, "智付", "通用女声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101013, "智辉", "新闻男声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101019, "智彤", "粤语女声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101030, "智柯", "通用男声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101054, "智友", "通用男声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101027, "智梅", "通用女声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101026, "智希", "通用女声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101004, "智云", "通用男声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101015, "智萌", "男童声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101011, "智燕", "新闻女声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101001, "智瑜", "情感女声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101021, "智瑞", "新闻男声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),
        VoicePreset(101016, "智甜", "女童声", GROUP_FINETUNE, "中文", maxSampleRate = 16000),

        // ---------------- 常用基础音色（仅支持 8k/16k，账号已验证可用） ----------------
        VoicePreset(101002, "智臻", "情感女声", GROUP_BASIC, "中文", maxSampleRate = 16000),
        VoicePreset(101003, "智薇", "情感女声", GROUP_BASIC, "中文", maxSampleRate = 16000),
        VoicePreset(101005, "智聪", "女声", GROUP_BASIC, "中文", maxSampleRate = 16000),
        VoicePreset(101006, "智美", "男声", GROUP_BASIC, "中文", maxSampleRate = 16000),
    )

    fun byId(id: Int): VoicePreset? = all.firstOrNull { it.id == id }

    fun byGroup(group: String): List<VoicePreset> = all.filter { it.group == group }

    /** 按名称或 ID 模糊搜索 */
    fun search(query: String): List<VoicePreset> {
        val q = query.trim()
        if (q.isEmpty()) return all
        return all.filter { it.name.contains(q, true) || it.id.toString().contains(q) }
    }

    /** 音色的展示文案；非预设 ID 显示为自定义 */
    fun label(id: Int): String {
        val vp = byId(id) ?: return "自定义（$id）"
        return "${vp.name} · ${vp.scene}（${vp.id}）"
    }
}
