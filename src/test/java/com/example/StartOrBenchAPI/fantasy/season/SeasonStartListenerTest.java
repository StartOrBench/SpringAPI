package com.example.StartOrBenchAPI.fantasy.season;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SeasonStartListenerTest {

    @Mock private ScheduleService scheduleService;
    @InjectMocks private SeasonStartListener listener;

    @Test
    void draftCompleted_generatesTheSchedule() {
        listener.onDraftCompleted(new DraftCompletedEvent(7L));

        verify(scheduleService).generate(7L, null);
        verify(scheduleService, never()).recordFailure(org.mockito.ArgumentMatchers.anyLong(), anyString());
    }

    @Test
    void generationFailure_isRecordedAndNeverEscapesToTheCaller() {
        doThrow(new IllegalStateException("no roster rules")).when(scheduleService).generate(7L, null);

        listener.onDraftCompleted(new DraftCompletedEvent(7L));

        verify(scheduleService).recordFailure(org.mockito.ArgumentMatchers.eq(7L), contains("no roster rules"));
    }

    @Test
    void ifRecordingTheFailureAlsoFails_stillNothingEscapes() {
        doThrow(new IllegalStateException("x")).when(scheduleService).generate(7L, null);
        doThrow(new IllegalStateException("db down")).when(scheduleService).recordFailure(org.mockito.ArgumentMatchers.anyLong(), anyString());

        listener.onDraftCompleted(new DraftCompletedEvent(7L));
    }
}
