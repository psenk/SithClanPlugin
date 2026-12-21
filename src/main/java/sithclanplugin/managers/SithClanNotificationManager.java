/*
 * Copyright (c) 2026, Kyanize
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package sithclanplugin.managers;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import com.google.inject.Inject;
import com.google.inject.Singleton;

import lombok.extern.slf4j.Slf4j;
import net.runelite.client.Notifier;
import sithclanplugin.SithClanConfig;
import sithclanplugin.eventschedule.SithClanDaySchedule;
import sithclanplugin.eventschedule.SithClanEvent;
import sithclanplugin.util.SithClanConstants;
import sithclanplugin.util.SithClanUtil;

@Slf4j
@Singleton
public class SithClanNotificationManager
{
    @Inject
    private ScheduledExecutorService executor;

    @Inject
    private Notifier notifier;

    @Inject
    private SithClanFileManager fileManager;

    @Inject
    private SithClanConfig config;

    private final List<ScheduledFuture<?>> scheduledNotifications = new ArrayList<>();

    private static final String EVENT_NOTIFICATION = "Clan event starting soon: "; // trailing space intentional

    /**
     * Schedule event notifications
     * 
     * @param schedule
     *                     ArrayList<SithClanDaySchedule> clan event schedule
     */
    public synchronized void scheduleNotifications(ArrayList<SithClanDaySchedule> schedule)
    {
        // start fresh
        cancelAllNotifications();

        // check if enabled in config
        if (!config.eventNotifications())
        {
            return;
        }

        // iterate thru schedule
        for (SithClanDaySchedule day : schedule)
        {
            for (SithClanEvent event : day.getEvents())
            {
                String eventTitle = SithClanUtil.removeEmojis(event.getEventTitle());

                // checks if event subscribed to
                if (!fileManager.isSubscribed(eventTitle))
                {
                    continue;
                }

                try
                {
                    // convert to users local time
                    ZonedDateTime eventTime = ZonedDateTime.of(
                            LocalDate.parse(day.getDate(), SithClanConstants.DATE_FORMATTER),
                            LocalTime.parse(event.getEventTime(), SithClanConstants.TIME_FORMATTER),
                            SithClanConstants.EST_ZONE);
                    ZonedDateTime alertTime = eventTime.minusMinutes(config.eventAlertTimeBuffer());
                    long delay = Duration.between(ZonedDateTime.now(), alertTime).toMillis();

                    // skip if alert time already passed
                    if (delay < 0)
                    {
                        continue;
                    }

                    // schedule event
                    scheduledNotifications.add(executor.schedule(() -> notifier.notify(EVENT_NOTIFICATION + eventTitle),
                            delay, TimeUnit.MILLISECONDS));
                } catch (Exception e)
                {
                    log.error("Exception while scheduling event notifications: {}", e.getMessage(), e);
                }
            }
        }
    }

    /**
     * Cancel all active notifications and clears scheduled notifications
     */
    private void cancelAllNotifications()
    {
        for (ScheduledFuture<?> future : scheduledNotifications)
        {
            future.cancel(false);
        }
        scheduledNotifications.clear();
    }

    /**
     * Cancel all notifications
     */
    public synchronized void shutDown()
    {
        cancelAllNotifications();
    }
}
