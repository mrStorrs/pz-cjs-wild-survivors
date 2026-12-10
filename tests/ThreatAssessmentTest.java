package com.cjstorrs.wildsurvivors;

import static com.cjstorrs.wildsurvivors.ThreatAssessment.Response.*;

public final class ThreatAssessmentTest {
    public static void main(String[] args) {
        var pressure = new ThreatAssessment();
        pressure.reset(0, 0);
        if (ThreatAssessment.approaching(3, 0, 0, .1f, false)
                || ThreatAssessment.approaching(3, 0, .1f, 0, false)
                || !ThreatAssessment.approaching(3, 0, -.1f, 0, false))
            throw new AssertionError("lateral or retreating movement counted as closing");
        pressure.observe(2, 0, false);
        pressure.observe(3, 0, false);
        if (pressure.response(4, false) != ENGAGE || pressure.response(1, false) != KITE
                || pressure.response(4, true) != KITE || pressure.clearance(0) >= pressure.clearance(4))
            throw new AssertionError("room, fatigue or approach sector ignored");
        pressure.reset(0, 0);
        pressure.observe(.12f, 0, false);
        if (!pressure.canFlee(4) || pressure.canFlee(0)) throw new AssertionError("could not escape contact safely");
        pressure.observe(-1.8f, 0, false);
        if (pressure.canFlee(4)) throw new AssertionError("escaped through a second zombie");
        pressure.reset(0, 0);
        pressure.observe(.01f, .01f, false);
        if (pressure.canFlee(1) || !pressure.canFlee(5)) throw new AssertionError("ran through a close zombie");
        pressure.reset(.3f, 0);
        pressure.observe(1.6f, 0, false);
        if (pressure.clearance(0) >= .1f || pressure.clearance(4) <= 2.25f)
            throw new AssertionError("step into grabbing range marked safe");
        pressure.observe(-2, 0, false);
        if (!pressure.flanked()) throw new AssertionError("rear approach ignored");
        pressure.reset(0, 0);
        if (pressure.flanked() || pressure.response(0, true) != ROUTINE)
            throw new AssertionError("previous threats leaked into a new assessment");
    }
}
