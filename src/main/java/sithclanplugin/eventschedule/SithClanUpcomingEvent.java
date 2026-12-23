package sithclanplugin.eventschedule;

import java.time.ZonedDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class SithClanUpcomingEvent
{
    private final SithClanEvent event;
    private final ZonedDateTime startTime;
}
