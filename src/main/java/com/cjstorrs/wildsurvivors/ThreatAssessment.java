package com.cjstorrs.wildsurvivors;

import java.util.Arrays;

final class ThreatAssessment {
    enum Response { ROUTINE, ENGAGE, KITE, SPLIT, WITHDRAW }
    static final int[] DX = {1, 1, 0, -1, -1, -1, 0, 1};
    static final int[] DY = {0, 1, 1, 1, 0, -1, -1, -1};
    private final float[] nearest = new float[8];
    private int count;
    private int occupied;
    private int escapeMask;
    private int close;
    private boolean flank;
    private float bestTime;

    private float centerX, centerY;

    void reset(float centerX, float centerY) {
        this.centerX = centerX;
        this.centerY = centerY;
        count = occupied = close = 0;
        escapeMask = 255;
        flank = false;
        bestTime = Float.POSITIVE_INFINITY;
        Arrays.fill(nearest, 25f);
    }

    static boolean approaching(float x, float y, float vx, float vy, boolean pursuing) {
        return x*x + y*y <= 2.25f || pursuing || x*vx + y*vy < -0.0001f;
    }

    boolean observe(float x, float y, boolean fast) {
        float distance = x*x + y*y;
        if (distance < 1.69f) close++;
        int side;
        if (Math.abs(y) < Math.abs(x)*0.4142f) side = x >= 0 ? 0 : 4;
        else if (Math.abs(x) < Math.abs(y)*0.4142f) side = y >= 0 ? 2 : 6;
        else side = x >= 0 ? (y >= 0 ? 1 : 7) : (y >= 0 ? 3 : 5);
        if ((occupied & ~(1 << side | 1 << ((side+1)&7) | 1 << ((side+7)&7))) != 0) flank = true;
        occupied |= 1 << side;
        for (int dir = 0; dir < 8; dir++) {
            float dx = x - centerX - DX[dir];
            float dy = y - centerY - DY[dir];
            float gap = dx * dx + dy * dy;
            nearest[dir] = Math.min(nearest[dir], gap);
            if ((gap < 1.44f || distance < 1.44f) && x*(centerX+DX[dir]) + y*(centerY+DY[dir]) > 0f)
                escapeMask &= ~(1 << dir);
        }
        count++;
        float time = fast ? distance / 6.25f : distance;
        if (time >= bestTime) return false;
        bestTime = time;
        return true;
    }

    // An actor already in grab range can escape by widening every unsafe gap along the step.
    boolean canFlee(int direction) { return (escapeMask & 1 << direction) != 0; }

    boolean crowded() { return close >= 2; }

    boolean flanked() { return flank; }

    float clearance(int dir) {
        return nearest[dir];
    }

    Response response(int exits, boolean depleted) {
        if (count == 0) return Response.ROUTINE;
        int pressure = count + (depleted ? 2 : 0) + (exits <= 1 ? 2 : 0);
        if (pressure >= 9) return Response.WITHDRAW;
        if (pressure >= 6) return Response.SPLIT;
        return flank || pressure >= 3 ? Response.KITE : Response.ENGAGE;
    }

}
