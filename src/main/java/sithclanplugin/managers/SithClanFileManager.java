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

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.Charset;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.google.inject.Inject;
import com.google.inject.Singleton;

import lombok.extern.slf4j.Slf4j;
import net.runelite.client.RuneLite;
import sithclanplugin.util.SithClanConstants;

// refactored dec 22

@Slf4j
@Singleton
public class SithClanFileManager
{
    @Inject
    private Gson gson;

    private final File localDirectory;
    private final File storedScheduleFile;
    private final File storedSubscriptionsFile;
    private ArrayList<String> cachedSubscriptions = null;

    private static final String EVENT_LOG_FILE_EXTENTION = ".txt";

    public SithClanFileManager()
    {
        this.localDirectory = new File(RuneLite.RUNELITE_DIR, SithClanConstants.LOCAL_DIRECTORY_NAME);
        this.storedScheduleFile = new File(localDirectory, SithClanConstants.STORED_SCHEDULE_NAME);
        this.storedSubscriptionsFile = new File(localDirectory, SithClanConstants.STORED_SUBSCRIPTIONS_NAME);
    }

    /**
     * SCHEDULE FUNCTIONS
     */

    /**
     * Check if local saved file exists.
     * 
     * @return boolean True if file exists
     */
    public boolean hasSavedSchedule()
    {
        return storedScheduleFile.length() > 0;
    }

    /**
     * Save event schedule to plugin folder.
     * 
     * @param data
     *                 String JSON schedule
     */
    public void saveScheduleLocally(String data)
    {
        try
        {
            Files.writeString(storedScheduleFile.toPath(), data, StandardCharsets.UTF_8);
        } catch (Exception e)
        {
            log.error("Exception while saving schedule to file: {}", e.getMessage(), e);
        }
    }

    /**
     * Get event schedule from local file.
     * 
     * @return String JSON schedule or null if no schedule
     */
    public String readScheduleFile()
    {
        if (!hasSavedSchedule())
        {
            return null;
        }
        try
        {
            String jsonSchedule = Files.readString(storedScheduleFile.toPath(), StandardCharsets.UTF_8);
            return jsonSchedule;
        } catch (Exception e)
        {
            log.error("Exception while reading schedule from file: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Save list of event subscriptions.
     * 
     * @param subscriptions
     *                          ArrayList<String> list of saved event subscriptions
     */
    private void saveSubscriptions(ArrayList<String> subscriptions)
    {
        try
        {
            Files.writeString(storedSubscriptionsFile.toPath(), gson.toJson(subscriptions), StandardCharsets.UTF_8);
        } catch (Exception e)
        {
            log.error("Exception while saving event subscriptions: {}", e.getMessage(), e);
        }
    }

    /**
     * Get list of saved or cached event subscriptions.
     * 
     * @return ArrayList<String> list of subscribed events
     */
    private ArrayList<String> loadSubscriptions()
    {
        if (cachedSubscriptions != null)
        {
            return cachedSubscriptions;
        }
        try
        {
            String input = readSubscriptionFile();

            if (input.isBlank())
            {
                cachedSubscriptions = new ArrayList<>();
                return cachedSubscriptions;
            }
            Type listType = new TypeToken<ArrayList<String>>()
            {
            }.getType();
            cachedSubscriptions = gson.fromJson(input, listType);
            return cachedSubscriptions;
        } catch (Exception e)
        {
            log.error("Exception while loading event subscriptions: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * Add new event subscription.
     * 
     * @param eventTitle
     *                       String title of event
     */
    public void addSubscription(String eventTitle)
    {
        ArrayList<String> subscriptions = loadSubscriptions();
        if (!subscriptions.contains(eventTitle))
        {
            subscriptions.add(eventTitle);
            saveSubscriptions(subscriptions);
        }
    }

    /**
     * Remove an event subscription.
     * 
     * @param eventTitle
     *                       String title of event
     */
    public void removeSubscription(String eventTitle)
    {
        ArrayList<String> subscriptions = loadSubscriptions();
        subscriptions.remove(eventTitle);
        saveSubscriptions(subscriptions);
    }

    /**
     * Check if user is subscribed to event.
     * 
     * @param eventTitle
     *                       String title of event
     * @return boolean True if event is subscribed to
     */
    public boolean isSubscribed(String eventTitle)
    {
        ArrayList<String> subscriptions = loadSubscriptions();
        return subscriptions.contains(eventTitle);
    }

    /**
     * Reads local subscription file.
     * 
     * @return String subscription file as string
     * @throws IOException
     */
    private String readSubscriptionFile() throws IOException
    {
        try
        {
            return Files.readString(storedSubscriptionsFile.toPath(), StandardCharsets.UTF_8);
        } catch (MalformedInputException e)
        {
            return Files.readString(storedSubscriptionsFile.toPath(), Charset.defaultCharset());
        }
    }

    /**
     * ATTENDANCE FUNCTIONS
     */

    /**
     * Read Clan Event Attendance plugin file.
     * 
     * @param file
     *                 File event log to read
     * @return String assembled event log text
     */
    public String readAttendanceFile(File file)
    {
        try
        {
            return Files.readString(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e)
        {
            log.error("Failed to read attendance file '{}'", file.getName(), e);
            return null;
        }
    }

    /**
     * Read most recent Clan Event Attendance plugin file.
     *
     * @return String file contents
     */
    public String readLatestAttendanceFile()
    {
        // get clan event attendance directory
        File dir = new File(RuneLite.RUNELITE_DIR, SithClanConstants.CLAN_EVENT_ATTENDANCE_DIR);

        if (!dir.exists() || !dir.isDirectory())
        {
            log.warn("Attendance directory not found: {}", dir.getAbsolutePath());
            return null;
        }

        // list all .txt files
        File[] files = dir.listFiles((d, name) -> name.endsWith(EVENT_LOG_FILE_EXTENTION));

        if (files == null || files.length == 0)
        {
            log.warn("No attendance files found in {}", dir.getAbsolutePath());
            return null;
        }

        // sort files by latest first
        File latest = Arrays.stream(files)
                .max(Comparator.comparingLong(file -> file.lastModified()))
                .orElse(null);

        if (latest == null)
        {
            return null;
        }
        return readAttendanceFile(latest);
    }

    /**
     * MISC FUNCTIONS
     */

    /**
     * Create plugin specific files and directories
     * 
     * @throws IOException
     */
    public void initializeFiles() throws IOException
    {
        // main plugin directory
        if (!localDirectory.exists())
        {
            localDirectory.mkdirs();
        }

        // saved event schedule file
        if (!storedScheduleFile.exists())
        {
            storedScheduleFile.createNewFile();
        }

        // event subscriptions file
        if (!storedSubscriptionsFile.exists())
        {
            storedSubscriptionsFile.createNewFile();
        }
    }
}
