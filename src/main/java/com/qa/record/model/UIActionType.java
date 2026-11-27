package com.qa.record.model;

/** High-level step categories recorded/synthesised by the recorder. */
public enum UIActionType {
    LAUNCH("launch"),
    CLICK("click"),
    TYPE("type"),
    WAIT("wait"),
    CHECK_TEXT("checkText"),
    CHECK_SCREENSHOT("checkScreenshot"),
    CLOSE("close");

    private final String code;

    UIActionType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static UIActionType fromCode(String code) {
        for (UIActionType v : values()) {
            if (v.code.equalsIgnoreCase(code)) {
                return v;
            }
        }
        return CLICK;
    }
}
