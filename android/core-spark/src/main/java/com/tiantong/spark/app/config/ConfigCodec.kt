package com.tiantong.spark.app.config

import com.tiantong.spark.app.config.model.*
import org.json.JSONArray
import org.json.JSONObject
import com.tiantong.spark.app.config.model.TemplateVar
import com.tiantong.spark.app.config.model.TemplateGroup
import com.tiantong.spark.app.config.model.ConversationTemplate
import com.tiantong.spark.app.config.model.MacroScript
import com.tiantong.spark.app.config.model.UserFunction
import com.tiantong.spark.app.config.model.ConversationSnapshot
import com.tiantong.spark.app.config.model.SandboxVar

object ConfigCodec {
    private const val KEY_VERSION = "version"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_DAILY_MESSAGE = "dailyMessage"
    private const val KEY_MCP_ENABLED = "mcpEnabled"
    private const val KEY_GROUPS = "groups"
    private const val KEY_CONVERSATIONS = "conversations"
    private const val KEY_SENT_DAYS = "sentDays"
    private const val KEY_SNAPSHOTS = "snapshots"
    private const val KEY_FORCED_RENEW = "forcedRenew"
    private const val KEY_FORCED_SKIP = "forcedSkip"
    private const val KEY_RENEW_RULES = "renewRules"
    private const val KEY_HOST_NOTE = "hostNote"
    private const val KEY_HOST_NOTE_AT = "hostNoteAt"
    private const val KEY_HOST_ALIVE_AT = "hostAliveAt"
    private const val KEY_WAKE_LOG = "wakeLog"
    private const val KEY_GUIDE_DISMISSED = "guideDismissed"
    private const val KEY_GUIDE_SEARCHED = "guideSearched"
    private const val KEY_GUIDE_SHARED = "guideShared"
    private const val KEY_ALARM_HOUR = "alarmHour"
    private const val KEY_ALARM_MINUTE = "alarmMinute"
    private const val KEY_ALARM_ASKED = "alarmAsked"
    private const val KEY_CHECK_AT_ALARM_ONLY = "checkAtAlarmOnly"
    private const val KEY_CHECK_WINDOW_MINUTES = "checkWindowMinutes"
    private const val KEY_LAUNCH_MODE = "launchMode"
    private const val KEY_AFTER_RUN_ACTION = "afterRunAction"
    private const val KEY_MUTE_DURING_RUN = "muteDuringRun"
    private const val KEY_RETRY_ENABLED = "retryEnabled"
    private const val KEY_RETRY_START_HOUR = "retryStartHour"
    private const val KEY_RETRY_START_MINUTE = "retryStartMinute"
    private const val KEY_RETRY_REPEAT_COUNT = "retryRepeatCount"
    private const val KEY_RETRY_INTERVAL_MIN = "retryIntervalMin"
    private const val KEY_RETRY_MAX_ROUNDS = "retryMaxRounds"
    private const val KEY_RETRY_ROUND = "retryRound"
    private const val KEY_RETRY_PENDING = "retryPending"
    private const val KEY_RETRY_DAY = "retryDay"
    private const val KEY_RELATION_SNAPSHOT = "relationSnapshotEnabled"
    private const val KEY_RELATION_COLLECT_REQUEST = "relationCollectRequested"
    private const val KEY_MEDIA_CAPTURE_REQUEST = "mediaCaptureRequested"
    private const val KEY_LAST_AUTO_DAY = "lastAutoDay"
    private const val KEY_LAST_AUTO_RUN_AT = "lastAutoRunAt"
    private const val KEY_MACROS = "macros"
    private const val KEY_FUNCTIONS = "functions"
        private const val KEY_SANDBOX = "sandbox"

    private const val INHERIT_BLANK = "blank"

    fun renewRulesJson(rules: RenewRules): JSONObject = JSONObject()
        .put("renewState2", rules.renewState2)
        .put("renewState3", rules.renewState3)
        .put("minDays", rules.minDays)
        .put("state3MinDays", rules.state3MinDays)
        .put("skipGroups", rules.skipGroups)
        .put("windowStart", rules.windowStart)
        .put("windowEnd", rules.windowEnd)
        .put("sendGapMinSec", rules.sendGapMinSec)
        .put("sendGapMaxSec", rules.sendGapMaxSec)
        .put("maxConsecutiveFailures", rules.maxConsecutiveFailures)
        .put("sendTimeoutSec", rules.sendTimeoutSec)

    fun encodeVars(variables: List<TemplateVar>): JSONArray =
        JSONArray().apply {
            variables.forEach { variable -> put(JSONObject().put("name", variable.name).put("expr", variable.expr)) }
        }

    fun decodeVars(array: JSONArray?): List<TemplateVar> =
        if (array == null) {
            emptyList()
        } else {
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { TemplateVar(it.optString("name"), it.optString("expr")) }
            }
        }

    fun encodeSnapshots(snapshots: List<ConversationSnapshot>): JSONArray {
        val array = JSONArray()
        snapshots.forEach { snapshot ->
            array.put(
                JSONObject()
                    .put("conversationId", snapshot.conversationId)
                    .put("name", snapshot.name)
                    .put("remark", snapshot.remark)
                    .put("avatar", snapshot.avatar)
                    .put("peerUid", snapshot.peerUid)
                    .put("days", snapshot.days)
                    .put("state", snapshot.state)
                    .put("stateText", snapshot.stateText)
                    .put("recoverDays", snapshot.recoverDays)
                    .put("recoverNeedDays", snapshot.recoverNeedDays)
                    .put("flameText", snapshot.flameText)
                    .put("expireText", snapshot.expireText)
                    .put("hasSpark", snapshot.hasSpark)
                    .put("needsRenewal", snapshot.needsRenewal)
                    .put("isGroup", snapshot.isGroup)
                    .put("updatedAt", snapshot.updatedAt)
                    .put("missCount", snapshot.missCount),
            )
        }
        return array
    }

    fun encode(config: SparkConfig): String {
        val groups = JSONArray()
        config.groups.forEach { group ->
            groups.put(
                JSONObject()
                    .put("id", group.id)
                    .put("name", group.name)
                    .put("body", group.body)
                    .put("updatedAt", group.updatedAt)
                    .put("variables", encodeVars(group.variables)),
            )
        }

        val conversations = JSONArray()
        config.conversations.forEach { template ->
            conversations.put(
                JSONObject()
                    .put("conversationId", template.conversationId)
                    .put("inheritFrom", template.inheritFrom ?: INHERIT_BLANK)
                    .put("body", template.body)
                    .put("parentHashAtSync", template.parentHashAtSync)
                    .put("autoSync", template.autoSync)
                    .put("updatedAt", template.updatedAt)
                    .put("selectedAt", template.selectedAt)
                    .put("variables", encodeVars(template.variables)),
            )
        }

        val sentDays = JSONObject()
        config.sentDays.forEach { (conversationId, day) -> sentDays.put(conversationId, day) }

        val snapshots = encodeSnapshots(config.snapshots)

        val macros = JSONArray()
        config.macros.forEach { macro ->
            macros.put(
                JSONObject()
                    .put("id", macro.id)
                    .put("name", macro.name)
                    .put("body", macro.body)
                    .put("appliesTo", JSONArray(macro.appliesTo.toList()))
                    .put("templateOnly", JSONArray(macro.templateOnly.toList()))
                    .put("updatedAt", macro.updatedAt),
            )
        }

        val sandbox = JSONArray()
        config.sandbox.forEach { item ->
            sandbox.put(JSONObject().put("owner", item.owner).put("key", item.key).put("value", item.value))
        }

        val functions = JSONArray()
        config.functions.forEach { fn ->
            functions.put(
                JSONObject()
                    .put("id", fn.id)
                    .put("name", fn.name)
                    .put("params", fn.params)
                    .put("body", fn.body)
                    .put("desc", fn.desc)
                    .put("updatedAt", fn.updatedAt),
            )
        }

        val rules = renewRulesJson(config.renewRules)

        return JSONObject()
            .put(KEY_VERSION, config.version)
            .put(KEY_ENABLED, config.enabled)
            .put(KEY_DAILY_MESSAGE, config.dailyMessage)
            .put(KEY_MCP_ENABLED, config.mcpEnabled)
            .put(KEY_GROUPS, groups)
            .put(KEY_CONVERSATIONS, conversations)
            .put(KEY_SENT_DAYS, sentDays)
            .put(KEY_SNAPSHOTS, snapshots)
            .put(KEY_FORCED_RENEW, JSONArray(config.forcedRenew.toList()))
            .put(KEY_FORCED_SKIP, JSONArray(config.forcedSkip.toList()))
            .put(KEY_RENEW_RULES, rules)
            .put(KEY_MACROS, macros)
            .put(KEY_FUNCTIONS, functions)
            .put(KEY_SANDBOX, sandbox)
            .put(KEY_HOST_NOTE, config.hostNote)
            .put(KEY_HOST_NOTE_AT, config.hostNoteAt)
            .put(KEY_HOST_ALIVE_AT, config.hostAliveAt)
            .put(KEY_WAKE_LOG, config.wakeLog)
            .put(KEY_GUIDE_DISMISSED, config.guideDismissed)
            .put(KEY_GUIDE_SEARCHED, config.guideSearched)
            .put(KEY_GUIDE_SHARED, config.guideShared)
            .put(KEY_ALARM_HOUR, config.alarmHour)
            .put(KEY_ALARM_MINUTE, config.alarmMinute)
            .put(KEY_ALARM_ASKED, config.alarmAsked)
            .put(KEY_CHECK_AT_ALARM_ONLY, config.checkAtAlarmOnly)
            .put(KEY_CHECK_WINDOW_MINUTES, config.checkWindowMinutes)
            .put(KEY_LAUNCH_MODE, config.launchMode)
            .put(KEY_AFTER_RUN_ACTION, config.afterRunAction)
            .put(KEY_MUTE_DURING_RUN, config.muteDuringRun)
            .put(KEY_RETRY_ENABLED, config.retryEnabled)
            .put(KEY_RETRY_START_HOUR, config.retryStartHour)
            .put(KEY_RETRY_START_MINUTE, config.retryStartMinute)
            .put(KEY_RETRY_REPEAT_COUNT, config.retryRepeatCount)
            .put(KEY_RETRY_INTERVAL_MIN, config.retryIntervalMin)
            .put(KEY_RETRY_MAX_ROUNDS, config.retryMaxRounds)
            .put(KEY_RETRY_ROUND, config.retryRound)
            .put(KEY_RETRY_PENDING, config.retryPending)
            .put(KEY_RETRY_DAY, config.retryDay)
            .put(KEY_RELATION_SNAPSHOT, config.relationSnapshotEnabled)
            .put(KEY_RELATION_COLLECT_REQUEST, config.relationCollectRequested)
            .put(KEY_MEDIA_CAPTURE_REQUEST, config.mediaCaptureRequested)
            .put(KEY_LAST_AUTO_DAY, config.lastAutoDay)
            .put(KEY_LAST_AUTO_RUN_AT, config.lastAutoRunAt)
            .toString()
    }

    fun decode(text: String): SparkConfig = decodeOrNull(text) ?: SparkConfig()

    fun decodeOrNull(text: String): SparkConfig? {
        if (text.isBlank()) return SparkConfig()
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null

        val groups = decodeGroups(root)

        val conversations = decodeConversations(root)

        val sentDays = decodeSentDays(root)

        val snapshots = decodeSnapshots(root)

        val macros = decodeMacros(root)

        val sandbox = decodeSandbox(root)

        val functions = decodeFunctions(root)

        val renewRules = decodeRenewRules(root)
        return SparkConfig(
            version = 4,
            enabled = root.optBoolean(KEY_ENABLED),
            dailyMessage = root.optString(KEY_DAILY_MESSAGE, "续火花～").ifBlank { "续火花～" },
            mcpEnabled = root.optBoolean(KEY_MCP_ENABLED, true),
            groups = groups,
            conversations = conversations,
            sentDays = sentDays,
            snapshots = snapshots,
            forcedRenew = root.readIdSet(KEY_FORCED_RENEW),
            forcedSkip = root.readIdSet(KEY_FORCED_SKIP),
            renewRules = renewRules,
            macros = macros,
            functions = functions,
            sandbox = sandbox,
            hostNote = root.optString(KEY_HOST_NOTE),
            hostNoteAt = root.optLong(KEY_HOST_NOTE_AT),
            hostAliveAt = root.optLong(KEY_HOST_ALIVE_AT),
            wakeLog = root.optString(KEY_WAKE_LOG),
            guideDismissed = root.optBoolean(KEY_GUIDE_DISMISSED),
            guideSearched = root.optBoolean(KEY_GUIDE_SEARCHED),
            guideShared = root.optBoolean(KEY_GUIDE_SHARED),
            alarmHour = root.optInt(KEY_ALARM_HOUR, -1),
            alarmMinute = root.optInt(KEY_ALARM_MINUTE, 0),
            alarmAsked = root.optBoolean(KEY_ALARM_ASKED),
            checkAtAlarmOnly = root.optBoolean(KEY_CHECK_AT_ALARM_ONLY, true),
            checkWindowMinutes = root.optInt(KEY_CHECK_WINDOW_MINUTES, 10),
            launchMode = root.optString(KEY_LAUNCH_MODE, "auto"),
            afterRunAction = root.optString(KEY_AFTER_RUN_ACTION, "restore"),
            muteDuringRun = root.optBoolean(KEY_MUTE_DURING_RUN, true),
            retryEnabled = root.optBoolean(KEY_RETRY_ENABLED, false),
            retryStartHour = root.optInt(KEY_RETRY_START_HOUR, 22),
            retryStartMinute = root.optInt(KEY_RETRY_START_MINUTE, 0),
            retryRepeatCount = root.optInt(KEY_RETRY_REPEAT_COUNT, 1),
            retryIntervalMin = root.optInt(KEY_RETRY_INTERVAL_MIN, 15),
            retryMaxRounds = root.optInt(KEY_RETRY_MAX_ROUNDS, 3),
            retryRound = root.optInt(KEY_RETRY_ROUND, 0),
            retryPending = root.optBoolean(KEY_RETRY_PENDING, false),
            retryDay = root.optString(KEY_RETRY_DAY, ""),
            relationSnapshotEnabled = root.optBoolean(KEY_RELATION_SNAPSHOT, false),
            relationCollectRequested = root.optBoolean(KEY_RELATION_COLLECT_REQUEST, false),
            mediaCaptureRequested = root.optBoolean(KEY_MEDIA_CAPTURE_REQUEST, false),
            lastAutoDay = root.optString(KEY_LAST_AUTO_DAY, ""),
            lastAutoRunAt = root.optLong(KEY_LAST_AUTO_RUN_AT, 0L),
        )
    }

    private fun decodeGroups(root: JSONObject): List<TemplateGroup> {
        val result = mutableListOf<TemplateGroup>()
        root.optJSONArray(KEY_GROUPS)?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                result +=
                    TemplateGroup(
                        id = item.optString("id"),
                        name = item.optString("name"),
                        body = item.optString("body"),
                        updatedAt = item.optLong("updatedAt"),
                        variables = decodeVars(item.optJSONArray("variables")),
                    )
            }
        }
        return result
    }
    private fun decodeConversations(root: JSONObject): List<ConversationTemplate> {
        val result = mutableListOf<ConversationTemplate>()
        root.optJSONArray(KEY_CONVERSATIONS)?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val parent = item.optString("inheritFrom", INHERIT_BLANK)
                result +=
                    ConversationTemplate(
                        conversationId = item.optString("conversationId"),
                        inheritFrom = if (parent.isEmpty() || parent == INHERIT_BLANK) SparkConfig.BUILTIN_BLANK else parent,
                        body = item.optString("body"),
                        parentHashAtSync = item.optString("parentHashAtSync"),
                        autoSync = item.optBoolean("autoSync"),
                        updatedAt = item.optLong("updatedAt"),
                        selectedAt = item.optLong("selectedAt"),
                        variables = decodeVars(item.optJSONArray("variables")),
                    )
            }
        }
        return result
    }
    private fun decodeSentDays(root: JSONObject): Map<String, String> {
        val result = mutableMapOf<String, String>()
        root.optJSONObject(KEY_SENT_DAYS)?.let { obj ->
            obj.keys().forEach { key -> result[key] = obj.optString(key) }
        }
        return result
    }
    private fun decodeSnapshots(root: JSONObject): List<ConversationSnapshot> {
        val result = mutableListOf<ConversationSnapshot>()
        root.optJSONArray(KEY_SNAPSHOTS)?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                result +=
                    ConversationSnapshot(
                        conversationId = item.optString("conversationId"),
                        name = item.optString("name"),
                        remark = item.optString("remark"),
                        avatar = item.optString("avatar"),
                        peerUid = item.optString("peerUid"),
                        days = item.optInt("days"),
                        state = item.optInt("state"),
                        stateText = item.optString("stateText"),
                        recoverDays = item.optInt("recoverDays"),
                        recoverNeedDays = item.optInt("recoverNeedDays"),
                        flameText = item.optString("flameText"),
                        expireText = item.optString("expireText"),
                        hasSpark = item.optBoolean("hasSpark"),
                        needsRenewal = item.optBoolean("needsRenewal"),
                        isGroup = item.optBoolean("isGroup"),
                        updatedAt = item.optLong("updatedAt"),
                        missCount = item.optInt("missCount"),
                    )
            }
        }
        return result
    }
    private fun decodeMacros(root: JSONObject): List<MacroScript> {
        val result = mutableListOf<MacroScript>()
        root.optJSONArray(KEY_MACROS)?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                result +=
                    MacroScript(
                        id = item.optString("id"),
                        name = item.optString("name"),
                        body = item.optString("body"),
                        appliesTo = item.readIdSet("appliesTo"),
                        templateOnly = item.readIdSet("templateOnly"),
                        updatedAt = item.optLong("updatedAt"),
                    )
            }
        }
        return result
    }
    private fun decodeSandbox(root: JSONObject): List<SandboxVar> {
        val result = mutableListOf<SandboxVar>()
        root.optJSONArray(KEY_SANDBOX)?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                result +=
                    SandboxVar(
                        owner = item.optString("owner"),
                        key = item.optString("key"),
                        value = item.optString("value"),
                    )
            }
        }
        return result
    }
    private fun decodeFunctions(root: JSONObject): List<UserFunction> {
        val result = mutableListOf<UserFunction>()
        root.optJSONArray(KEY_FUNCTIONS)?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                result +=
                    UserFunction(
                        id = item.optString("id"),
                        name = item.optString("name"),
                        params = item.optString("params"),
                        body = item.optString("body"),
                        desc = item.optString("desc"),
                        updatedAt = item.optLong("updatedAt"),
                    )
            }
        }
        return result
    }
    private fun decodeRenewRules(root: JSONObject): RenewRules {
        val rulesObj = root.optJSONObject(KEY_RENEW_RULES)
        return if (rulesObj == null) {
            RenewRules()
        } else {
                RenewRules(
                    renewState2 = rulesObj.optBoolean("renewState2", true),
                    renewState3 = rulesObj.optBoolean("renewState3", true),
                    minDays = rulesObj.optInt("minDays", 0),
                    state3MinDays = rulesObj.optInt("state3MinDays", 0),
                    skipGroups = rulesObj.optBoolean("skipGroups", false),
                    windowStart = rulesObj.optInt("windowStart", 0),
                    windowEnd = rulesObj.optInt("windowEnd", 0),
                    sendGapMinSec = rulesObj.optInt("sendGapMinSec", 0),
                    sendGapMaxSec = rulesObj.optInt("sendGapMaxSec", 0),
                    maxConsecutiveFailures = rulesObj.optInt("maxConsecutiveFailures", 2),
                    sendTimeoutSec = rulesObj.optInt("sendTimeoutSec", 15),
                )
            }
    }

    private fun JSONObject.readIdSet(key: String): Set<String> {
        val array = optJSONArray(key) ?: return emptySet()
        return (0 until array.length()).mapNotNull { array.optString(it).takeIf { id -> id.isNotEmpty() } }.toSet()
    }
}
