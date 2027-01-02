package com.orijua.mitofus.feature.mob;

/** What a player near the cracked stone of the Field of the Fallen can tell about the Lord of the Bones, and the text that says it. */
public enum StoneReadiness {
    RESTING("message.mitofus.fallen_field_resting"),
    WAITING_FOR_NIGHT("message.mitofus.fallen_field_waiting"),
    READY("message.mitofus.fallen_field_ready"),
    UNDERWAY("message.mitofus.fallen_field_underway"),
    UNCERTAIN("message.mitofus.fallen_field_uncertain");

    private final String messageKey;

    StoneReadiness(String messageKey) {
        this.messageKey = messageKey;
    }

    public String messageKey() {
        return messageKey;
    }

    /**
     * The state of a stone. A warning or a boss in sight comes before everything; a boss that the stone remembers and nobody
     * can find may be far away or gone, so the stone is never called ready (nor resting) then.
     *
     * @param warning        the ground has trembled and the boss is about to rise
     * @param bossFound      the boss of the stone is alive and loaded
     * @param bossRemembered the stone remembers a boss, found or not
     * @param resting        the rest after a defeat is not over
     * @param dark           it is night, or the boss does not wait for it
     */
    public static StoneReadiness of(boolean warning, boolean bossFound, boolean bossRemembered, boolean resting, boolean dark) {
        if (warning || bossFound) {
            return UNDERWAY;
        }
        if (bossRemembered) {
            return UNCERTAIN;
        }
        if (resting) {
            return RESTING;
        }
        return dark ? READY : WAITING_FOR_NIGHT;
    }
}
