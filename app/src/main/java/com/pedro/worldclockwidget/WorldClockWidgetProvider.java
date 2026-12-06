package com.pedro.worldclockwidget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.util.TypedValue;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Home-screen widget showing four segments on a single horizontal line, plus
 * a UK-style weekday-and-date line at the bottom. Each segment is a small
 * white label above a larger white 24-hour time:
 *
 *     Paris        Brasilia        New York        (alarm symbol)
 *     14:32          09:32           08:32            07:00
 *              Wednesday, 7 December 2026
 *
 * - Fully transparent background, white text only.
 * - The label row is a fixed 16dp tall on every segment, so the city names
 *   and the alarm symbol are vertically aligned.
 * - The alarm segment shows a white alarm-clock symbol. When the next alarm
 *   is tomorrow or later, the abbreviated weekday is shown next to the
 *   symbol; when the alarm is today or no alarm is set, only the symbol.
 * - The time under the symbol is "--:--" when no alarm is set.
 * - The bottom line shows the weekday and date in UK style
 *   ("Wednesday, 7 December 2026") in the same font and size as the city
 *   names.
 * - Times for Europe/Paris, America/Sao_Paulo (Brasilia time) and
 *   America/New_York, computed from the system IANA timezone data (the same
 *   data the native Clock app uses), so daylight-saving transitions match.
 * - Tapping the widget opens the native Clock app (alarms screen).
 * - The line refreshes every minute via a minute-tick alarm, delivered
 *   exactly on the minute whenever the system allows exact alarms (Android
 *   12+ requires the user to allow "Alarms & reminders" for the app), and
 *   immediately after boot, timezone/time changes, alarm changes and app
 *   updates.
 */
public class WorldClockWidgetProvider extends AppWidgetProvider {

    private static final String ACTION_TICK = "com.pedro.worldclockwidget.TICK";
    private static final long MINUTE_MS = 60_000L;

    /** IANA ids for the three fixed zones, in display order. */
    private static final String[] ZONE_IDS = {
            "Europe/Paris", "America/Sao_Paulo", "America/New_York"
    };

    /** Time view ids matching ZONE_IDS order, plus the alarm view. */
    private static final int[] TIME_VIEW_IDS = {
            R.id.time_paris, R.id.time_brasilia, R.id.time_new_york, R.id.time_alarm
    };

    // ------------------------------------------------------------------ //
    // AppWidgetProvider callbacks
    // ------------------------------------------------------------------ //

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        pushUpdate(context, manager, appWidgetIds);
        scheduleNextMinute(context);
    }

    @Override
    public void onEnabled(Context context) {
        scheduleNextMinute(context);
    }

    @Override
    public void onDisabled(Context context) {
        cancelTicks(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
                                          int appWidgetId, Bundle newOptions) {
        // The widget was resized: re-render so text auto-fits the new size.
        pushUpdate(context, manager, new int[]{appWidgetId});
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent == null ? null : intent.getAction();
        if (ACTION_TICK.equals(action)
                || AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(
                    new ComponentName(context, WorldClockWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                pushUpdate(context, manager, ids);
                scheduleNextMinute(context);
            } else {
                cancelTicks(context);
            }
        }
    }

    // ------------------------------------------------------------------ //
    // Rendering
    // ------------------------------------------------------------------ //

    private static void pushUpdate(Context context, AppWidgetManager manager, int[] ids) {
        Date now = new Date(System.currentTimeMillis());
        String[] texts = new String[TIME_VIEW_IDS.length];
        for (int i = 0; i < ZONE_IDS.length; i++) {
            texts[i] = zoneTime(ZONE_IDS[i], now);
        }
        texts[texts.length - 1] = nextAlarmText(context);
        String alarmWeekday = alarmWeekdayText(context);
        String dateLine = new SimpleDateFormat("EEEE, d MMMM yyyy", Locale.UK)
                .format(now);

        for (int id : ids) {
            RemoteViews views = new RemoteViews(context.getPackageName(),
                    R.layout.world_clock_widget);
            for (int i = 0; i < TIME_VIEW_IDS.length; i++) {
                views.setTextViewText(TIME_VIEW_IDS[i], texts[i]);
            }
            views.setTextViewText(R.id.label_alarm_weekday, alarmWeekday);
            views.setTextViewText(R.id.date_line, dateLine);

            // On Android 8.0+ the layout's auto-size feature fits each time to
            // its segment. Older versions get an explicit size estimated from
            // the widget dimensions.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                Bundle opts = manager.getAppWidgetOptions(id);
                float minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
                float minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64);
                float sp = Math.max(12f, Math.min(40f,
                        Math.min(minW / 11f, minH * 0.45f)));
                for (int viewId : TIME_VIEW_IDS) {
                    views.setTextViewTextSize(viewId,
                            TypedValue.COMPLEX_UNIT_SP, sp);
                }
            }

            PendingIntent openClock = clockAppPendingIntent(context);
            if (openClock != null) {
                views.setOnClickPendingIntent(R.id.widget_root, openClock);
            }
            manager.updateAppWidget(id, views);
        }
    }

    /** 24-hour time in the given zone, e.g. "14:32". */
    private static String zoneTime(String zoneId, Date date) {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.getDefault());
        f.setTimeZone(TimeZone.getTimeZone(zoneId));
        return f.format(date);
    }

    /**
     * Next alarm time scheduled by the native Clock app, from the system
     * alarm clock (AlarmManager.getNextAlarmClock()). Returns "--:--" when no
     * alarm is set.
     */
    private static String nextAlarmText(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        AlarmManager.AlarmClockInfo info = am == null ? null : am.getNextAlarmClock();
        if (info == null) {
            return "--:--";
        }
        return new SimpleDateFormat("HH:mm", Locale.getDefault())
                .format(new Date(info.getTriggerTime()));
    }

    /**
     * Weekday label for the alarm segment: empty when no alarm is set or the
     * alarm is today; abbreviated weekday ("Mon") when the alarm is tomorrow
     * or later.
     */
    private static String alarmWeekdayText(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        AlarmManager.AlarmClockInfo info = am == null ? null : am.getNextAlarmClock();
        if (info == null) {
            return "";
        }
        java.util.Calendar today = java.util.Calendar.getInstance();
        java.util.Calendar then = java.util.Calendar.getInstance();
        then.setTimeInMillis(info.getTriggerTime());
        boolean sameDay = today.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR)
                && today.get(java.util.Calendar.DAY_OF_YEAR) == then.get(java.util.Calendar.DAY_OF_YEAR);
        if (sameDay) {
            return "";
        }
        return new SimpleDateFormat("EEE", Locale.getDefault())
                .format(new Date(info.getTriggerTime()));
    }

    /**
     * Pending intent that opens the native Clock app. Prefers the standard
     * SHOW_ALARMS action; falls back to launching the default app that can
     * set alarms.
     */
    private static PendingIntent clockAppPendingIntent(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent showAlarms = new Intent(AlarmClock.ACTION_SHOW_ALARMS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Intent target = showAlarms;
        if (showAlarms.resolveActivity(pm) == null) {
            List<ResolveInfo> handlers = pm.queryIntentActivities(
                    new Intent(AlarmClock.ACTION_SET_ALARM), 0);
            if (handlers != null && !handlers.isEmpty()) {
                target = pm.getLaunchIntentForPackage(
                        handlers.get(0).activityInfo.packageName);
            }
        }
        if (target == null) {
            return null;
        }
        return PendingIntent.getActivity(context, 1, target, piFlags());
    }

    // ------------------------------------------------------------------ //
    // Per-minute refresh
    // ------------------------------------------------------------------ //

    /**
     * Schedules the minute tick 100 ms after the next minute boundary.
     * An exact alarm is used whenever the system allows it (on Android 12+
     * the user must grant "Alarms & reminders" for the app), so the widget
     * changes its minute within a fraction of a second of the clock app.
     * Without that grant the system batches inexact alarms and the tick can
     * arrive several seconds late. Non-wakeup (RTC) keeps it battery
     * friendly: while the screen is off the device sleeps and the update
     * simply happens when it wakes.
     */
    private static void scheduleNextMinute(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(
                new ComponentName(context, WorldClockWidgetProvider.class));
        if (ids == null || ids.length == 0) {
            return;
        }
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        long now = System.currentTimeMillis();
        long next = (now / MINUTE_MS + 1) * MINUTE_MS + 100L;
        PendingIntent pi = tickPendingIntent(context);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            boolean canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                    || am.canScheduleExactAlarms();
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC, next, pi);
            } else {
                am.set(AlarmManager.RTC, next, pi);
            }
        } else {
            am.set(AlarmManager.RTC, next, pi);
        }
    }

    private static void cancelTicks(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(tickPendingIntent(context));
        }
    }

    private static PendingIntent tickPendingIntent(Context context) {
        Intent i = new Intent(context, WorldClockWidgetProvider.class);
        i.setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(context, 0, i, piFlags());
    }

    private static int piFlags() {
        return PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        ? PendingIntent.FLAG_IMMUTABLE : 0);
    }
}
