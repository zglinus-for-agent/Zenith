package com.etrisad.zenith.ui.components

import com.etrisad.zenith.ui.navigation.Screen

object FeatureInfoRegistry {

    fun infoFor(route: String?, category: String? = null): FeatureInfo? = when {
        route == Screen.Home.route -> home
        route == Screen.Focus.route -> focus
        route == Screen.Settings.route -> settings
        route == Screen.UsageStats.route -> usageStats
        route == Screen.Bedtime.route -> bedtime
        route == Screen.Alarm.route -> alarm
        route == Screen.GracePeriod.route -> gracePeriod
        route == Screen.EyeCare.route -> eyeCare
        route == Screen.ReelsShield.route -> reelsShield
        route == Screen.RedirectShield.route -> redirectShield
        route == Screen.AppCategories.route -> appCategories
        route?.startsWith("app_detail") == true -> appDetail
        route == Screen.Lockdown.route -> lockdown
        route == Screen.TamperProtection.route -> tamperProtection
        route == Screen.Pomodoro.route -> pomodoro
        route == Screen.PausePoint.route -> pausePoint
        route == Screen.Profile.route -> profile
        route == Screen.Achievements.route -> achievements
        route == Screen.Level.route -> level
        route == Screen.Recap.route -> recap
        route?.startsWith("pause_point_type") == true -> pausePointType
        route == Screen.OverlayAppearance.route -> overlayAppearance
        route == Screen.GSFlexCustomizer.route -> gsFlexCustomizer
        route == Screen.DatabaseDebug.route -> databaseDebug
        route == Screen.DataRepairment.route -> dataRepairment
        route == Screen.SystemUsageDebug.route -> systemUsageDebug
        route == Screen.FontTest.route -> fontTest
        route?.startsWith("settings_category") == true -> when (category?.lowercase()) {
            "features" -> featuresCategory
            "appearance" -> appearanceCategory
            "performance" -> performanceCategory
            "privacy" -> privacyCategory
            "data management" -> dataManagementCategory
            "developer" -> developerCategory
            else -> null
        }
        else -> null
    }

    private val home = FeatureInfo(
        title = "首页",
        summary = "每日看板：屏幕时间、连续天数，以及 Zenith 各项功能的快捷入口。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "用实时进度条对照今日屏幕时间与每日目标，并显示当前连续天数。",
                "对比今天与昨天，并标出本周趋势。",
                "展示生效中的目标与屏蔽，随时看清是什么在守护你的注意力。"
            ),
            FeatureInfoSections.whatYoullSee(
                "带动效的使用看板：波浪进度条、连续天数火焰徽章，以及昨日与趋势卡片。",
                "使用历史日历（点按柱条查看某一天）与可展开的常用应用列表。",
                "快捷操作栏（睡眠、闹钟、统计、番茄钟），以及带生效目标与屏蔽的应用、网站标签页。"
            ),
            FeatureInfoSections.tips(
                "点按看板可改每日目标，另有 2 小时、4 小时、6 小时等预设。",
                "在任意位置下拉即可刷新统计。",
                "全新安装约需积累 3 天数据，历史与趋势才可靠。"
            )
        )
    )

    private val focus = FeatureInfo(
        title = "专注",
        summary = "干扰控制中枢：应用与网站屏蔽、使用目标、拦截计划都在这里。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "屏蔽会在你打开所选应用或网站时直接拦下，或先设一道关。",
                "目标让应用自由使用，只要不超限额，就能拿到连续天数与奖励。",
                "智能计划按设定的日期与时间自动开启屏蔽。"
            ),
            FeatureInfoSections.whatYoullSee(
                "应用、网站标签页列出生效中的目标、生效中的屏蔽与计划，表头可排序。",
                "展开式 + 按钮，用来添加屏蔽、目标或计划。",
                "锁定模式时段内禁止编辑时，顶部显示红色横幅。"
            ),
            FeatureInfoSections.tips(
                "长按任意条目进入多选，继续长按可增选其他条目。",
                "删除需刻意完成 3 根拉杆的确认题，用一点阻力让你再想想。",
                "屏蔽网站需开启无障碍服务。"
            )
        )
    )

    private val settings = FeatureInfo(
        title = "设置",
        summary = "全局偏好，也是 Zenith 各类配置分区的入口。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "控制全局行为：屏幕时间目标、应急使用额度充值、延迟开启时长、一天起始时间与权限。",
                "分流到各分类设置：功能、外观、性能、数据管理与开发者。",
                "负责应用更新与查看更新日志。"
            ),
            FeatureInfoSections.whatYoullSee(
                "精选轮播，展示更新与快捷入口。",
                "通用设置分区，以及每个分类一张卡片。",
                "关于分区，含开发者模式开关与更新选项。"
            ),
            FeatureInfoSections.tips(
                "若已开启，打开应用时自动检查更新；否则点手动检查按钮。",
                "绕过限制与私密及隐藏应用，在通用设置内的弹层中管理。",
                "在关于里开启开发者模式，解锁额外分类与工具。"
            )
        )
    )

    private val redirectShield = FeatureInfo(
        title = "重定向屏蔽",
        summary = "触发应用在前台时打开被屏蔽的应用，直接把你弹回桌面。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "触发应用处于前台时打开任一被屏蔽应用，会直接返回桌面。",
                "白名单应用不受限制，仍可打开被屏蔽应用而不会被弹回。"
            ),
            FeatureInfoSections.whatYoullSee(
                "总开关、无障碍服务关闭时的警告，以及三组独立应用列表。",
                "被屏蔽应用、白名单应用、触发应用各自打开全屏多选器，支持搜索、全选与逐项勾选。"
            ),
            FeatureInfoSections.tips(
                "挑几个你真正会用的触发应用，每次打开它们，屏蔽就会启动。",
                "若仍需主动进入被屏蔽应用，把桌面或可信应用加入白名单。",
                "需保持 Zenith 的无障碍服务开启，才能识别应用切换。"
            )
        )
    )

    private val usageStats = FeatureInfo(
        title = "使用情况访问",
        summary = "按日、小时、应用、网站与专注分类深入分析屏幕时间，并给出个人洞察。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "把使用拆成屏蔽、目标、其他三类，看清时间真正花在哪。",
                "识别高峰时段、效率得分、使用时段与时间画像（如夜猫子）。"
            ),
            FeatureInfoSections.whatYoullSee(
                "各分类环形图、按小时柱状图（睡眠时段带底色）与一周趋势日历。",
                "按小时下钻列表（「HH:00 使用的应用」），可按使用时长或最近使用排序。",
                "亮点与关于你两个分区，含热力图、快照时间戳与本周统计。"
            ),
            FeatureInfoSections.tips(
                "点按环形图某一段，即可在所有图表中高亮该分类。",
                "点按任一小时柱条展开应用明细；点按时间画像卡片跳到你的高峰时段。",
                "下拉刷新；开启智能修复后还会重算不一致的记录。"
            )
        )
    )

    private val bedtime = FeatureInfo(
        title = "睡眠模式",
        summary = "夜间模式：睡眠时段帮你远离干扰应用，并用连续天数来激励。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "睡眠时段拦截未允许的应用，守约一晚，连续天数就加一。",
                "可选配套：睡前放松提醒、勿扰与睡前限制。"
            ),
            FeatureInfoSections.whatYoullSee(
                "呼吸式大倒计时环，显示睡眠时段的开始或结束时间，另配星期选择。",
                "当前与最佳连续天数卡片、睡眠时段活动小时图，以及历史与效率卡片。",
                "允许的应用、睡前放松提醒、勿扰与限制的设置卡片。"
            ),
            FeatureInfoSections.tips(
                "在时段中途关闭睡眠模式，需完成最严格的确认（10 秒内拉 10 根拉杆）。",
                "把可信应用（如音乐、电话）加入允许的应用，即可跳过睡眠拦截，但其屏蔽与目标照旧生效。",
                "点按活动柱条，查看该小时具体用了哪些应用。"
            )
        )
    )

    private val alarm = FeatureInfo(
        title = "闹钟",
        summary = "完整的闹钟，专为把你叫下床，并与 Zenith 的防赖床机制打通。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "闹钟响了要过起床关卡才能关：停顿点关闭任务、语音口令、音量渐强与稍后提醒次数限制。",
                "关闭后可自动打开选定的「起床」应用，帮你启动晨间流程。"
            ),
            FeatureInfoSections.whatYoullSee(
                "按天分组的闹钟卡片，含名称、超大时间、实时倒计时标签与重复、震动图标。",
                "排序控件（时间、名称、最近）、添加闹钟的 + 按钮，以及详细编辑弹层。",
                "今天生效的闹钟以主色容器底高亮。"
            ),
            FeatureInfoSections.tips(
                "左右滑动闹钟条目可编辑或删除。",
                "长按进入选择模式批量删除（3 根拉杆确认）。",
                "改动闹钟时间或重复日会自动重新启用；顶部总开关统一管控所有闹钟。"
            )
        )
    )

    private val gracePeriod = FeatureInfo(
        title = "宽限期",
        summary = "每天一段计划好的窗口（最长 2 小时），期间 Zenith 的所有限制暂停，让屏蔽可持续，而不是绝对化。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "窗口内，屏蔽、计划与睡眠模式都不拦截任何应用。",
                "窗口之外所有保护自动恢复，无需手动重开。",
                "可选每周编辑锁定（默认关闭）：开启后，每周只能改一次窗口或日期，且每次改动只对这些设置上锁 7 天，绝不影响应用屏蔽。"
            ),
            FeatureInfoSections.whatYoullSee(
                "开关卡片、呼吸式倒计时环（「宽限期还剩…」/「距开始…」）与时间选择器。",
                "星期选择器，让窗口只在所选日期生效。",
                "每周编辑锁定卡片（默认关闭），生效期间显示倒计时提示；每次改动前都会弹确认框，确认后才开始锁定。"
            ),
            FeatureInfoSections.tips(
                "窗口（最长 2 小时）与重复日要规划得现实，再仔细核对确认框。开启编辑锁定后，哪怕只取消一天，也算用掉当周那次改动。",
                "支持跨零点时段，窗口可以横跨午夜。",
                "窗口定下来后再开每周编辑锁定，防止一时冲动改动；关掉锁定需完成 10 根拉杆确认。",
                "在生效中途关闭窗口需完成 10 根拉杆确认，但不占用当周改动次数；只有改窗口和日期才算。",
                "想在宽限期之外也保护设置，可配合锁定模式。"
            )
        )
    )

    private val eyeCare = FeatureInfo(
        title = "护眼",
        summary = "执行 20-20-20 法则：连续用屏一段时间后，弹出不可跳过的短暂休息层。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "统计连续使用时长，到点强制短暂休息，让眼睛缓一缓。",
                "用屏时长与休息时长都可调。"
            ),
            FeatureInfoSections.whatYoullSee(
                "开关卡片、用屏时长滑杆（1–60 分钟）与休息时长滑杆（5–60 秒）。",
                "开启后，用屏时间一到即弹出全屏休息层。"
            ),
            FeatureInfoSections.tips(
                "经典建议是用屏约 20 分钟后远眺约 20 秒，两个滑杆都能自行调整。",
                "滑杆松手才生效，可随意拖到合适数值。",
                "休息层刻意不可跳过，这正是它的意义。"
            )
        )
    )

    private val reelsShield = FeatureInfo(
        title = "短视频屏蔽",
        summary = "短视频共用一个每日限额，可另设单应用限额，到限自动返回。按识别精度把应用分为完全支持、部分支持与未测试。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "统计各受支持应用中看过的短视频，所有短视频流共用同一个每日限额。",
                "完全支持的应用识别精准；部分支持的应用在评论区、帖子详情等次级页面偶有漏计或重复计数。",
                "未测试的应用照常计数，但识别逻辑没做专门调优。",
                "所有受支持应用共用一个每日限额，同时保留今日各应用的明细。",
                "可为单个应用设低于共用限额的上限，以更严的那个为准。",
                "共用限额或单应用上限用完后，打开或滑动短视频会自动返回。"
            ),
            FeatureInfoSections.whatYoullSee(
                "显示剩余条数的环形进度，旁边是今日用量、生效应用、累计总数与屏蔽状态卡片。",
                "设定限额用的输入框，含共用每日限额，以及单应用用量列表里的单独上限。",
                "受支持应用选择器，以及按应用拆分的 14 天历史图。"
            ),
            FeatureInfoSections.tips(
                "需开启 Zenith 的无障碍服务，滑动识别依赖完整无障碍模式。",
                "识别算法只统计短视频流，不会计入首页信息流、评论或帖子文字。",
                "忙碌的日子调低共用限额，单应用上限会同步收紧。悬浮层会显示剩余额度与当前连看条数。"
            )
        )
    )

    private val appDetail = FeatureInfo(
        title = "应用详情",
        summary = "单个应用的一切：使用量、连续天数、限额，以及挂在其上的屏蔽或目标。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "显示今日用量与该应用限额、目标的对照，以及昨日对比、趋势与连续天数。",
                "可直接管理该应用的屏蔽或目标，包括临时暂停。"
            ),
            FeatureInfoSections.whatYoullSee(
                "顶部为应用图标（被屏蔽时变暗）、连续天数徽章与屏蔽、目标类型标签。",
                "「今日用量」主卡、昨日与趋势统计卡、21 天历史图与小时图。",
                "耗电量、用量高峰时段，以及存在专注设置时的暂停、删除操作。"
            ),
            FeatureInfoSections.tips(
                "用顶栏的铅笔图标打开该应用的屏蔽、目标设置弹层。",
                "暂停会通过拉杆弹层让你选时长；删除需完成 3 根拉杆确认。",
                "下拉刷新统计。"
            )
        )
    )

    private val lockdown = FeatureInfo(
        title = "锁定模式",
        summary = "设定时段，期间完全禁止在专注页编辑，守住你的设置不被未来的你改掉。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "锁定时段内无法新增、编辑或删除屏蔽、目标与计划。",
                "在生效中途关闭锁定模式，需完成最严格的确认。"
            ),
            FeatureInfoSections.whatYoullSee(
                "开关卡片与大型倒计时环（「距锁定开始…」；生效时变红显示「距结束…」）。",
                "开始与结束时间选择器、星期选择器，以及关闭锁定模式按钮。"
            ),
            FeatureInfoSections.tips(
                "把锁定设在你最容易冲动的时段（比如深夜）。",
                "开启刻意做得简单；关闭需在 10 秒内拉完 10 根拉杆，且生效期间不能改时间与日期。",
                "配合宽限期，让休息是计划好的，而不是临时起意。"
            )
        )
    )

    private val tamperProtection = FeatureInfo(
        title = "防篡改",
        summary = "防卸载：Zenith 注册为设备管理器，卸载前 Android 会多要一步确认。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "把 Zenith 注册为设备管理器，卸载前 Android 需先解除激活。",
                "关闭或变更保护，需输入自设的 4–8 位 PIN。",
                "可选在锁定时段内禁止关闭保护。"
            ),
            FeatureInfoSections.whatYoullSee(
                "状态卡片显示保护是否生效，或在应用外被撤销了设备管理器权限。",
                "开启时弹出设备管理器激活提示，每次敏感操作都要输入 PIN。"
            ),
            FeatureInfoSections.tips(
                "提前设好 PIN，这是应用内关闭保护的唯一途径。",
                "若 Android 列表里已没有 Zenith，点重新激活恢复保护。",
                "恢复出厂设置或在系统设置里停用设备管理器无法拦截；一旦发生，Zenith 会给出提示。"
            )
        )
    )

    private val pomodoro = FeatureInfo(
        title = "番茄钟",
        summary = "专注计时器：把工作切成若干时段，中间插入短休息，可选应用锁定与经验值奖励。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "循环执行专注与休息，时长、时段数与长休息间隔都可配置。",
                "可选在整个时段内屏蔽干扰应用，关闭需先解一道确认题。",
                "放松模式跳过番茄钟屏蔽，只保留你平时设的 Zenith 屏蔽，经验值最多少给 5%。",
                "完成一个专注时段，按时长获得经验值。",
                "每日番茄钟连续天数会加成经验值：每连一天 +1%，第 30 天封顶 +30%。"
            ),
            FeatureInfoSections.whatYoullSee(
                "大型波浪圆形倒计时，在专注、休息与暂停状态之间切换配色。",
                "番茄钟连续天数卡片，含当前与最佳连续天数，以及下一时段的经验值倍率。",
                "配置时长、时段数、应用保护开关与允许的应用的卡片。",
                "可命名、保存、载入与删除的预设（如「工作」「学习」）。"
            ),
            FeatureInfoSections.tips(
                "允许的应用留空，时段内将屏蔽所有非系统应用。",
                "提前结束时段需完成 10 根拉杆确认，开始前想清楚。",
                "暂停时应用屏蔽照旧，但放行通知；休息有 30 分钟冷却。",
                "只想要计时与经验值、不想多一层应用锁定，就开放松模式。",
                "保持番茄钟连续天数，经验值加成可一路涨到 30 天时的 1.30 倍上限。"
            )
        )
    )

    private val pausePoint = FeatureInfo(
        title = "停顿点",
        summary = "拦截弹层放行前，得先完成一个小任务，用一点减速挡住无意识的解锁。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "拦截触发后，需先完成一个随机的已启用任务才能继续。",
                "用下方开关决定哪些任务类型可能出现。"
            ),
            FeatureInfoSections.whatYoullSee(
                "各任务类型卡片与独立开关（等待、呼吸、走动、二维码 / NFC 扫描、数字滑块、开关、算术、计数、打字、选目标应用）。",
                "二维码 / NFC 扫描：显示已保存的码与标签数量，并可直接跳到设置页。",
                "顶部开关可快速启用或停用整个功能。"
            ),
            FeatureInfoSections.tips(
                "多开几种任务，让挑战保持不可预测。",
                "若启用二维码 / NFC 扫描，请先登记码或标签，否则任务无法完成。",
                "启用的类型越少解锁越快，越多阻力越强。"
            )
        )
    )

    private val profile = FeatureInfo(
        title = "个人资料",
        summary = "你的身份、常用应用、活动热力图、连续天数、经验等级与成就，全部离线计算。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "显示横幅、头像、名称与简介（点编辑图标即可修改）。",
                "常用应用前三取自增量快照，每次打开都不必重算全部历史。"
            ),
            FeatureInfoSections.whatYoullSee(
                "活动热力图、屏幕时间连续天数，以及奖励「不超屏蔽限额、达成目标」的经验等级。",
                "尝试 Zenith 功能获得的探索徽章，以及分级的积累徽章（星、月、日、彗星、王冠、钻石、奖杯）。",
                "分享按钮，把资料渲染成图片，发到哪儿都行。"
            ),
            FeatureInfoSections.tips(
                "经验值每天结算一次：屏蔽按没用完的余量给分，目标按达成或超出目标给分。",
                "成就等级用自绘罗马数字，靠更长的连续天数与更多省下的时间往上爬。"
            )
        )
    )

    private val achievements = FeatureInfo(
        title = "成就",
        summary = "所有徽章集中于此：尝试功能得的探索徽章，以及带解锁记录的分级积累徽章。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "按探索与积累分组列出全部成就，并显示实时进度。",
                "点按徽章查看详情：等级阶梯（前一档、当前、下一档）与解锁日期。"
            ),
            FeatureInfoSections.whatYoullSee(
                "分组条目，含进度条与数值目标。",
                "从星到奖杯的自绘罗马数字等级图标。"
            ),
            FeatureInfoSections.tips(
                "新解锁还会在个人资料页弹出一条弹性横幅。"
            )
        )
    )

    private val recap = FeatureInfo(
        title = "回顾",
        summary = "你这一月的专注全景：个性化 Zenith 专注胶囊卡片、分标签汇总，以及沉浸式故事回放。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "按已记录的使用数据，为本月或更早时段生成个性化专注胶囊卡片。",
                "该时段满 7 个记录日与 3 个应用后解锁。",
                "在卡片上直接播放回顾故事，用沉浸式动画呈现你的屏幕时间、应用亮点与习惯。",
                "数据都在读取时即时计算，修复数据、恢复备份或删除应用都会立刻反映。"
            ),
            FeatureInfoSections.whatYoullSee(
                "个性化专注胶囊卡片，带你装备的资料外形、自定义横幅与时段标签，旁边是分标签的汇总卡（时间、应用、分类、习惯）。",
                "往期存档，可翻看过去的回顾与洞察。",
                "在主页分享或复制该时段的文字汇总，并在功能里管理每月回顾通知。"
            )
        )
    )

    private val level = FeatureInfo(
        title = "等级",
        summary = "你的经验等级、等级奖励与每日经验记录。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "统计总经验值并显示升级进度，等级越高所需经验越多。",
                "等级里程碑解锁称号、头像边框、资料外形与背景外形，可在卡片行中装备。",
                "屏蔽按不超限额拿经验值：用得越少给得越多，超限则归零。",
                "目标达成即得经验值，超出目标另有加成。",
                "完成番茄钟专注时段按时长给经验值，放松模式略少。",
                "完成引导步骤还会给一次性经验值奖励。"
            ),
            FeatureInfoSections.whatYoullSee(
                "从「初启」到「无尽」的称号，头像环由单色长到 5 色渐变，资料外形与背景外形各有独立轨道。",
                "每组第 5 个环带动态：玫瑰发光，潟湖、糖果、春意与永恒旋转。",
                "已解锁奖励变为主色，未解锁的保持中性色，直到等级达标。",
                "按天翻页的每日经验卡片，含日期标签、当天省下的屏幕时间、相对前一天的变化，以及可展开的经验明细，说明哪些屏蔽、目标与专注时段贡献了经验。"
            ),
            FeatureInfoSections.tips(
                "点按已解锁奖励即可装备，再点一次卸下。",
                "左右滑动每日经验卡片，或点日期标签切换日期，再展开经验明细看当天经验从哪来。",
                "每日经验只保留最近 30 个记录日，更早的自动清理。",
                "装备的称号也会显示在分享的资料卡片上。"
            )
        )
    )

    private val pausePointType = FeatureInfo(
        title = "停顿点任务",
        summary = "逐项调校每个停顿点任务的表现，让难度符合你的本意。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "用滑杆与开关分别设定各任务类型的规模与时长。",
                "这里设的数值，就是停顿点弹层实际使用的数值。"
            ),
            FeatureInfoSections.whatYoullSee(
                "顶部卡片说明该任务类型。",
                "各类型对应的控件，例如等待时长、呼吸轮数、步数、格数、算术范围、计数目标或打字文字池。",
                "二维码扫描与 NFC 扫描可在此页直接登记码与标签。"
            ),
            FeatureInfoSections.tips(
                "改动即时保存，对下一次生成的停顿任务生效。",
                "若启用二维码扫描，请先登记码，否则任务无法完成；NFC 标签同理。",
                "「选择应用」会自动用你的目标应用。",
                "默认值与原始值一致，没动过的任务表现与之前完全相同。"
            )
        )
    )

    private val overlayAppearance = FeatureInfo(
        title = "浮层外观",
        summary = "自定义屏蔽与拦截弹层的外观，并可实时预览真实效果。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "控制内容被拦截时弹出的底部弹层配色、透明度与布局。"
            ),
            FeatureInfoSections.whatYoullSee(
                "实时预览卡片，以「示例应用」渲染真实弹层。",
                "配色色块（含动态与自定义）、不透明度滑杆与全屏开关。"
            ),
            FeatureInfoSections.tips(
                "拖动不透明度滑杆时盯住预览，挑一个看得清又不刺眼的档位。",
                "自定义会解锁色相滑杆，配色完全由你定。",
                "全屏会让弹层铺满屏幕；小弹层总让你忍不住偷看周围时，这个更管用。"
            )
        )
    )

    private val gsFlexCustomizer = FeatureInfo(
        title = "GS Flex 设计器",
        summary = "逐样式实时调校 Zenith 的 Google Sans Flex 可变字型。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "按文字样式调整字体轴（字重、字宽等），并即时预览效果。"
            ),
            FeatureInfoSections.whatYoullSee(
                "预览卡片，含字标、标题与正文样例。",
                "预设标签（Zenith / Neo / Impact / Airy），以及解锁精细轴滑杆的自定义开关。"
            ),
            FeatureInfoSections.tips(
                "先从预设入手，再打开「使用自定义变量」微调各个轴。",
                "继续试验前，先用复制或保存留住喜欢的配置。"
            )
        )
    )

    private val featuresCategory = FeatureInfo(
        title = "功能",
        summary = "开关 Zenith 的各项行为模块：界面浮层、通知、入口控制、触发条件与统计跟踪。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "界面浮层：总用量胶囊、会话悬浮窗、用量速览与当前日程。",
                "入口控制：正念入口在打开应用前先做停顿；激励解锁随目标完成逐步放开屏蔽。",
                "触发条件：弹层时暂停媒体、限额前提前提醒、电量重置后重新统计，以及网站自动跟踪。"
            ),
            FeatureInfoSections.whatYoullSee(
                "分组的开关与子设置，并可跳转到宽限期、护眼、番茄钟、锁定模式与停顿点。"
            ),
            FeatureInfoSections.tips(
                "激励解锁在目标完成 25% 与 50% 时各给一次额外使用；关闭它会开始 1 小时倒计时，期间仍可取消。",
                "提前提醒会在限额前 5 分钟把你踢出应用，很适合当预警。"
            )
        )
    )

    private val appearanceCategory = FeatureInfo(
        title = "外观",
        summary = "把 Zenith 调成你的样子：主题、字体、动态取色、表现力配色与导航布局。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "选择浅色或深色主题、应用字体（含 GS Flex 设计器）、Android 12+ 的动态取色与表现力配色。",
                "悬浮标签栏、浮层外观等布局选项也在这里。"
            ),
            FeatureInfoSections.whatYoullSee(
                "主题与字体选择器、动态取色和表现力配色开关，以及布局开关。"
            ),
            FeatureInfoSections.tips(
                "动态取色跟随壁纸；表现力配色在此基础上再加一层更活泼的强调色。",
                "从这里进浮层外观，给拦截弹层本身换样式。"
            )
        )
    )

    private val performanceCategory = FeatureInfo(
        title = "性能",
        summary = "在响应速度与耗电之间取舍：预设方案、夜间暂停监控与识别调优。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "性能方案决定 Zenith 识别应用打开的激进程度（越高越灵敏，也越费电）。",
                "闲置时段会在夜间暂停监控；即时识别借助无障碍服务立即检查。",
                "自定义调优按场景开放轮询间隔滑杆。"
            ),
            FeatureInfoSections.whatYoullSee(
                "可选方案圆钮、闲置时段选择器，以及带重置按钮的阈值滑杆。"
            ),
            FeatureInfoSections.tips(
                "此页改动需点悬浮的「应用设置」按钮才生效，未应用前返回会被拦下。",
                "觉得识别慢，先调高方案，再去动自定义滑杆。",
                "开启即时识别更准，但需要无障碍服务。"
            )
        )
    )

    private val privacyCategory = FeatureInfo(
        title = "隐私与数据",
        summary = "决定 Zenith 可以观察、保存与写入备份的内容，敏感应用在处理前就被排除。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "「私密与隐藏应用」是同一弹层里的两档：私密应用完全忽略并清除记录；隐藏应用照常监控，但不计入统计。",
                "受限无障碍模式只把服务用于应用切换事件，关闭浏览器 URL 跟踪与内容、文字读取。",
                "通知隐私可让指定应用免于拦截，并避免保存消息标题与正文。"
            ),
            FeatureInfoSections.whatYoullSee(
                "统一的私密与隐藏应用选择器，含私密、隐藏两个标签，通用设置与隐私里都能进入。",
                "无障碍模式开关、通知拦截控件、免拦截通知的应用列表，以及内容存储开关。",
                "通知隐私说明，以及云端与本地备份概览。"
            ),
            FeatureInfoSections.tips(
                "银行、验证器、健康、通讯类应用建议设为私密；只想隐藏屏幕时间又不想停掉监控时，用隐藏。",
                "绕过限制只是跳过计划、屏蔽与目标，应用仍被统计。想让某个应用彻底不参与，请用私密与隐藏应用。",
                "拦截模式可以反转名单：白名单放行你允许的应用；黑名单则除你选中的以外全部放行。",
                "想只拦截、不保存消息文字，就关掉保存通知内容。",
                "Android 自动备份不含使用与通知数据库，而你在数据管理里做的本地备份会包含它，请妥善私存。"
            )
        )
    )

    private val dataManagementCategory = FeatureInfo(
        title = "数据管理",
        summary = "备份并恢复整套 Zenith 设置，换机或重装都不丢。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "自动备份按 3–24 小时间隔，把快照存到你选的文件夹。",
                "手动备份按需导出；恢复会把一切还原并重启应用。"
            ),
            FeatureInfoSections.whatYoullSee(
                "备份与恢复卡片，含上次备份时间、间隔标签与操作按钮。",
                "同步与维护选项，例如进入时同步。"
            ),
            FeatureInfoSections.tips(
                "自动备份位置选个云同步文件夹（如 Drive），设备之外也留一份。",
                "恢复前会先显示元数据确认弹层，核对日期再继续。"
            )
        )
    )

    private val developerCategory = FeatureInfo(
        title = "开发者",
        summary = "进阶工具：数据库编辑器、修复工具、实时日志、引导重跑与界面测试入口。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "编辑原始记录（连续天数、全局统计）、查看数据库，并运行智能修复。",
                "可重跑引导流程，并提供功能测试入口（浮层、语音合成、字体）。"
            ),
            FeatureInfoSections.whatYoullSee(
                "数据库编辑器、数据库记录查看器、系统使用情况抓取与数据修复入口。",
                "实时数据库与浮层日志查看器，以及各类测试启动项。"
            ),
            FeatureInfoSections.tips(
                "除非你清楚自己在改什么，否则优先用智能修复，别手改。",
                "报 bug 时日志查看器很有用，把输出一并附上。"
            )
        )
    )

    private val databaseDebug = FeatureInfo(
        title = "数据库记录",
        summary = "查看 Zenith 保存的每一条每日使用记录。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "列出全部每日使用记录，可查看统计器究竟采集了什么。"
            ),
            FeatureInfoSections.whatYoullSee(
                "记录列表（带分析加载态），以及「管理结转」悬浮按钮，可按小时查看或删除结转条目。"
            ),
            FeatureInfoSections.tips(
                "用这个只读查看器核对图表上的数字是否合理。",
                "只有在你清楚它会影响重算后的历史时，才删除结转条目。"
            )
        )
    )

    private val dataRepairment = FeatureInfo(
        title = "数据修复",
        summary = "检测并修复使用历史中缺失或前后矛盾的日期。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "扫描历史里的空缺或错误数值，并带你逐项修复所选日期。",
                "一切正常时显示成功状态。"
            ),
            FeatureInfoSections.whatYoullSee(
                "要么显示「数据一切正常！」，要么列出可修复的日期。",
                "高级修复模式开关，开启后会显示今天与已有记录的日期。"
            ),
            FeatureInfoSections.tips(
                "重装应用或改过系统时间设置后，跑一次。",
                "高级模式会覆盖已有记录，只有数值明显不对时才用。"
            )
        )
    )

    private val systemUsageDebug = FeatureInfo(
        title = "系统使用情况抓取",
        summary = "按 Digital Wellbeing 的算法，直接从 Android 的 UsageStatsManager 取诊断基准数据。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "直接从系统取使用事件，与 Zenith 自己的数据库对照。"
            ),
            FeatureInfoSections.whatYoullSee(
                "「系统使用情况（21 天）」图表，并附算法说明。"
            ),
            FeatureInfoSections.tips(
                "设计上只读，这里不会改动你的数据。",
                "用它判断数据对不上，是 Android 本身还是 Zenith 的存储造成的。"
            )
        )
    )

    private val fontTest = FeatureInfo(
        title = "M3 表现力编辑器",
        summary = "可变字体试验场，用来试字号阶梯、预设与轴值。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "以展示字号渲染样例与字样，快速判断排版改动的效果。"
            ),
            FeatureInfoSections.whatYoullSee(
                "自定义文本、字号阶梯样例与预设三个标签，以及全局字体轴滑杆。"
            ),
            FeatureInfoSections.tips(
                "在自定义里随便输入，压测大字号下的字形。",
                "用预设能快速对比不同轴组合。"
            )
        )
    )

    private val appCategories = FeatureInfo(
        title = "应用分类",
        summary = "把已安装的应用与网站归入功能分类，洞察更清晰，拦截更顺手。",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "把应用与网站归入内置分类（社交、效率、游戏、娱乐等）或自定义分类。",
                "用波浪进度指示与计数，展示已分类与未分类的完成比例。",
                "提供分类筛选，以及批量或逐个归类。"
            ),
            FeatureInfoSections.whatYoullSee(
                "圆形波浪进度头部，显示整体归类完成度，以及应用、网站、自定义分类的小标签。",
                "搜索栏，快速找到应用与网站。",
                "分组列出你的自定义分类、网站与已安装应用，含所属分类标签与推荐徽章。"
            ),
            FeatureInfoSections.tips(
                "点按任一应用或网站条目，打开分类选择器改挂到别的分类。",
                "用右下角的悬浮按钮新建自定义分类。",
                "推荐分类会自动识别，帮你快速归类常见应用。"
            )
        )
    )
}
