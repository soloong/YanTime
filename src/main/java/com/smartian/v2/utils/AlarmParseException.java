package com.smartian.v2.utils;

import com.smartian.v2.AlarmParseResult.ErrorCode;

/** Typed internal failure, still compatible with callers catching IllegalArgumentException. */
public final class AlarmParseException extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;
    public final ErrorCode code;
    public final int start;
    public final int end;
    public AlarmParseException(ErrorCode code) { this(code, -1, -1); }
    public AlarmParseException(ErrorCode code, int start, int end) {
        super(code.getMessage()); this.code = code; this.start = start; this.end = end;
    }
}
