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

package sithclanplugin.eventschedule;

import java.lang.reflect.Type;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;

import javax.inject.Inject;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.google.inject.Singleton;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import sithclanplugin.SithClanConfig;
import sithclanplugin.managers.SithClanFileManager;
import sithclanplugin.managers.SithClanNotificationManager;
import sithclanplugin.util.SithClanConstants;
import sithclanplugin.util.SithClanState;
import sithclanplugin.util.SithClanUtil;

/**
 * Event Schedule Object
 */

@Slf4j
@Getter
@Singleton
public class SithClanEventSchedule
{
    @Inject
    private OkHttpClient httpClient;

    @Inject
    private Gson gson;

    @Inject
    private SithClanConfig config;

    @Inject
    private SithClanState state;

    @Inject
    private SithClanFileManager fileManager;

    @Inject
    private SithClanNotificationManager notificationManager;

    private volatile ArrayList<SithClanDaySchedule> schedule;
    private ZonedDateTime lastTimeScheduleFetched;
    private ArrayList<String> scheduleErrors = new ArrayList<>();

    private static final int SCHEDULE_FETCH_COOLDOWN_MINUTES = 5;

    public SithClanEventSchedule()
    {
        schedule = new ArrayList<>();
        lastTimeScheduleFetched = null;
    }

    /**
     * HTTP FUNCTIONS
     */

    /**
     * Create and send an HTTP GET request to obtain the event schedule
     * 
     * @return String event schedule string in HTTP response body
     */
    private String getEventSchedule()
    {
        return SithClanUtil.sendGetRequest(httpClient, SithClanConstants.EVENT_SCHEDULE_URI);
    }

    /**
     * Create and send HTTP POST request to post new event schedule
     * 
     * @param jsonData
     *                     String JSON event schedule in string format
     * @return String HTTP Response body with status code
     */
    private String postEventSchedule(String jsonData)
    {
        return SithClanUtil.sendPostRequest(httpClient, config.senateApiKey(), jsonData,
                SithClanConstants.EVENT_SCHEDULE_URI);
    }

    /**
     * PARSING FUNCTIONS
     */

    /**
     * Get event schedule
     * Includes 5 min rate limiting
     * Save schedule locally
     * Schedule event notifications
     * 
     * @return int SithClanPluginConstants status code value
     */
    public int parseScheduleFromGet()
    {
        // rate limiting
        if (SithClanUtil.isRateLimited(lastTimeScheduleFetched, SCHEDULE_FETCH_COOLDOWN_MINUTES,
                state.isSenateMember()))
        {
            log.debug("Schedule fetch skipped: rate limited");
            return SithClanConstants.STATUS_RATE_LIMITED;
        }

        // get fresh event schedule
        String jsonSchedule = getEventSchedule();
        if (jsonSchedule == null)
        {
            return SithClanConstants.STATUS_NOT_FOUND;
        }
        // convert schedule to JSON
        this.schedule = deserializeSchedule(jsonSchedule);
        // saves schedule
        fileManager.saveScheduleLocally(jsonSchedule);
        // refresh rate limiting
        this.lastTimeScheduleFetched = ZonedDateTime.now();
        // schedule event notifications
        notificationManager.scheduleNotifications(schedule);
        return SithClanConstants.STATUS_OK;
    }

    /**
     * Take String input and converts to JSON format for posting
     * Save schedule locally
     * Schedule notifications
     * 
     * @param scheduleInput
     *                          String event schedule from plugin text box
     * @return int SithClanPluginConstants status code value
     */
    public int parseScheduleForPost(String scheduleInput)
    {
        scheduleErrors = new ArrayList<>();
        if (scheduleInput.isBlank())
        {
            log.warn("Schedule post failed: no input");
            return SithClanConstants.STATUS_BAD_INPUT;
        }
        // split input into list of strings
        String[] scheduleInputList = scheduleInput.split("\\r?\\n");
        // turn list into event schedule
        ArrayList<SithClanDaySchedule> newSchedule = convertSchedule(scheduleInputList);
        if (newSchedule == null || newSchedule.isEmpty())
        {
            log.warn("Schedule conversion failed.");
            return SithClanConstants.STATUS_BAD_INPUT;
        }
        // rejects dates and times that cannot be displayed
        scheduleErrors = findScheduleErrors(newSchedule);
        if (!scheduleErrors.isEmpty())
        {
            log.warn("Schedule validation failed: {}", scheduleErrors);
            return SithClanConstants.STATUS_BAD_INPUT;
        }
        // store schedule as JSON object
        String data = gson.toJson(newSchedule);

        // post schedule
        String response = postEventSchedule(data);
        if (response == null)
        {
            return SithClanConstants.STATUS_NOT_FOUND;
        }
        this.schedule = newSchedule;
        // save schedule
        fileManager.saveScheduleLocally(data);
        // schedule event notifications
        notificationManager.scheduleNotifications(schedule);
        return SithClanConstants.STATUS_OK;
    }

    /**
     * Get event schedule from local file
     * 
     * @return int SithClanPluginConstants status code value
     */
    public int parseScheduleFromFile()
    {
        try
        {
            // load schedule from local file
            String jsonSchedule = fileManager.readScheduleFile();
            if (jsonSchedule == null || jsonSchedule.isBlank())
            {
                log.warn("Schedule loading from file failed: no file input");
                return SithClanConstants.STATUS_BAD_INPUT;
            }
            // convert schedule to JSON
            this.schedule = deserializeSchedule(jsonSchedule);
            // schedule event notifications
            notificationManager.scheduleNotifications(schedule);
            return SithClanConstants.STATUS_OK;
        } catch (Exception e)
        {
            log.error("Exception during loading local schedule file: {}", e.getMessage(), e);
            return SithClanConstants.STATUS_NOT_FOUND;
        }
    }

    /**
     * MISC FUNCTIONS
     */

    /**
     * Convert event schedule String list into custom object list
     * 
     * @param scheduleInput
     *                          event schedule in String[] list
     * @return ArrayList<SithClanDaySchedule> converted event schedule
     */
    private ArrayList<SithClanDaySchedule> convertSchedule(String[] scheduleInput)
    {
        // tracking states
        SithClanDaySchedule currentDay = null;
        SithClanEvent currentEvent = null;

        ArrayList<SithClanDaySchedule> newSchedule = new ArrayList<>();

        // iterate through schedule list
        for (String line : scheduleInput)
        {
            if (line.isBlank())
            {
                continue;
            }
            line = line.trim();
            // parse event date
            if (line.startsWith("--"))
            {
                // add previous day created
                if (currentDay != null)
                {
                    if (currentEvent != null)
                    {
                        currentDay.getEvents().add(currentEvent);
                        currentEvent = null;
                    }
                    newSchedule.add(currentDay);
                }

                // create and setup day
                currentDay = new SithClanDaySchedule();
                currentDay.setDate(line.substring(2).trim());
                currentDay.setEvents(new ArrayList<>());
            }
            // parse event title
            else if (line.startsWith("-"))
            {
                if (currentDay == null)
                {
                    return null;
                }
                // add previous event created to day
                if (currentEvent != null)
                {
                    currentDay.getEvents().add(currentEvent);
                }
                // create and setup event
                currentEvent = new SithClanEvent();
                currentEvent.setEventTitle(line.substring(1));
                currentEvent.setEventMiscInfo(new ArrayList<>());
            }
            // parse event time
            else if (currentEvent != null && currentEvent.getEventTime() == null)
            {
                currentEvent.setEventTime(line);
            }

            // parse event host (optional info)
            else if (currentEvent != null && line.startsWith("Hosted by:"))
            {
                currentEvent.setEventHost(line.substring("Hosted by:".length()).trim());
            }

            // parse event location
            else if (currentEvent != null && line.startsWith("🌎"))
            {
                currentEvent.setEventLocation(line);
            }

            // parse event repetition (optional info)
            else if (currentEvent != null && line.startsWith("**"))
            {
                currentEvent.setEventRepeated(true);
            }

            // parse misc event info (optional info)
            else
            {
                if (currentEvent == null)
                {
                    continue;
                }
                currentEvent.getEventMiscInfo().add(line);
            }
        }

        // add final event
        if (currentEvent != null)
        {
            if (currentDay == null)
            {
                return null;
            }
            currentDay.getEvents().add(currentEvent);
        }

        // add final day
        if (currentDay != null)
        {
            newSchedule.add(currentDay);
        }

        return newSchedule;
    }

    /**
     * Deserialize JSON string to ArrayList of SithClanDaySchedule objects
     * 
     * @param jsonSchedule
     *                         JSON String of event schedule
     * @return ArrayList<SithClanDaySchedule> deserialized event schedule
     */
    private ArrayList<SithClanDaySchedule> deserializeSchedule(String jsonSchedule)
    {
        // convert schedule to JSON
        // java generic type erasure workaround
        Type scheduleType = new TypeToken<ArrayList<SithClanDaySchedule>>()
        {
        }.getType();
        return gson.fromJson(jsonSchedule, scheduleType);
    }

    /**
     * Load schedule received during plugin startup
     * 
     * @param startupSchedule
     *                            ArrayList<SithClanDaySchedule> event schedule
     * @param startupJson
     *                            String json string for saving
     */
    public void loadStartupSchedule(ArrayList<SithClanDaySchedule> startupSchedule, String startupJson)
    {
        // save schedule
        this.schedule = startupSchedule;
        // save schedule locally
        fileManager.saveScheduleLocally(startupJson);
        // refresh rate limiting
        this.lastTimeScheduleFetched = ZonedDateTime.now();
        // schedule event notifications
        notificationManager.scheduleNotifications(schedule);
    }

    /**
     * Find dates and times plugin would be unable to read.
     * 
     * @param schedule
     *                     Sith Clan event schedule for the day
     * @return ArrayList list of errors
     */
    private ArrayList<String> findScheduleErrors(ArrayList<SithClanDaySchedule> schedule)
    {
        ArrayList<String> errors = new ArrayList<>();
        for (SithClanDaySchedule day : schedule)
        {
            if (!isValid(() -> LocalDate.parse(day.getDate(), SithClanConstants.DATE_FORMATTER)))
            {
                errors.add("Bad date: \"" + day.getDate() + "\" (use 3/2/2026 format)");
            }
            for (SithClanEvent event : day.getEvents())
            {
                if (!isValid(() -> LocalTime.parse(event.getEventTime(), SithClanConstants.TIME_FORMATTER)))
                {
                    errors.add(day.getDate() + ", " + event.getEventTitle() + ": bad time \"" + event.getEventTime()
                            + "\" (use 8:00 PM format)");
                }
            }
        }
        return errors;
    }

    /**
     * Check if parsing succeeds.
     * 
     * @param parse
     *                  Runnable to parse.
     * @return boolean True if successful.
     */
    private boolean isValid(Runnable parse)
    {
        try
        {
            parse.run();
            return true;
        } catch (Exception e)
        {
            return false;
        }
    }

    /**
     * Gets next upcoming event on the schedule.
     * 
     * @return SithClanUpcomingEvent upcoming event object
     */
    public SithClanUpcomingEvent findNextEvent()
    {
        ArrayList<SithClanDaySchedule> currentSchedule = schedule;
        if (currentSchedule == null)
        {
            return null;
        }

        ZonedDateTime now = ZonedDateTime.now();
        SithClanUpcomingEvent nextEvent = null;

        for (SithClanDaySchedule day : currentSchedule)
        {
            if (day.getEvents() == null)
            {
                continue;
            }
            for (SithClanEvent event : day.getEvents())
            {
                try
                {
                    ZonedDateTime startTime = SithClanUtil.toLocalEventTime(day.getDate(), event.getEventTime());
                    if (startTime.isAfter(now) && (nextEvent == null || startTime.isBefore(nextEvent.getStartTime())))
                    {
                        nextEvent = new SithClanUpcomingEvent(event, startTime);
                    }
                } catch (Exception e)
                {
                    log.warn("Skipping event with unreadable date or time: {}", event.getEventTitle());
                }
            }
        }
        return nextEvent;
    }
}
