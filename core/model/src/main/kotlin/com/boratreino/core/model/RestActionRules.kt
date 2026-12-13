package com.boratreino.core.model

/** What the rest-timer notification's action logs. */
object RestActionRules {
    /**
     * The set "Log set" would log now: this session's last working set, as a draft. Null for cardio or when this
     * session has no working set yet.
     */
    fun nextDraft(lastTime: List<WorkoutSet>, thisSession: List<WorkoutSet>, kind: MachineKind): SetDraft? {
        if (kind == MachineKind.CARDIO) return null
        if (thisSession.working().isEmpty()) return null
        return LoggingRules.prefill(lastTime, thisSession, null, kind)
    }
}
