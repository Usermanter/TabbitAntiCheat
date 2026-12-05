package com.tabbit.ac.data;

import com.tabbit.ac.check.CheckType;

/** 一条违规记录。 */
public class ViolationEntry {

    private final long time;
    private final CheckType check;
    private final int vl;
    private final String info;

    public ViolationEntry(long time, CheckType check, int vl, String info) {
        this.time = time;
        this.check = check;
        this.vl = vl;
        this.info = info == null ? "" : info;
    }

    public long time() {
        return time;
    }

    public CheckType check() {
        return check;
    }

    public int vl() {
        return vl;
    }

    public String info() {
        return info;
    }
}
