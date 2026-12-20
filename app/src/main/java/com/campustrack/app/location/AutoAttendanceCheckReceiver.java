package com.campustrack.app.location;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Receives inexact periodic wakeups to verify campus location during active
 * scheduled classes for users who were already inside campus before class began.
 */
public class AutoAttendanceCheckReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null) {
            return;
        }
        AutoAttendanceEvaluator.verifyLocationAndEvaluate(context.getApplicationContext());
    }
}
