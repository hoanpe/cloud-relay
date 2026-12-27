// SPDX-License-Identifier: Apache-2.0
// Cloud Relay modification to MediaPipe Tasks 0.10.35. The original factory is
// replaced at build time. The app always selects the upstream no-op logger.
package com.google.mediapipe.tasks.core.logging;

import android.content.Context;

public final class TasksStatsLoggerFactory {
    private TasksStatsLoggerFactory() {}
    public static TasksStatsLogger create(Context context, String task, String mode) {
        return TasksStatsDummyLogger.create(context, task, mode);
    }
}
