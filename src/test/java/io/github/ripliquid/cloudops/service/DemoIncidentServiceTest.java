package io.github.ripliquid.cloudops.service;

import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.ripliquid.cloudops.model.Incident;
import io.github.ripliquid.cloudops.model.IncidentStatus;
import io.github.ripliquid.cloudops.model.Severity;
import io.github.ripliquid.cloudops.repository.DemoIncidentRepository;
import io.github.ripliquid.cloudops.repository.DemoIncidentRepository.Entry;
import io.github.ripliquid.cloudops.repository.DemoIncidentRepository.Snapshot;

class DemoIncidentServiceTest {

    private final DemoIncidentRepository repository = mock(DemoIncidentRepository.class);
    private final DemoIncidentService service = new DemoIncidentService(repository);

    @Test
    void privateIdReturnsNoDataBeforeReadingDemoStorage() {
        assertNull(service.getIncidentById("12345678-1234-1234-1234-123456789012"));
        verifyNoInteractions(repository);
    }

    @Test
    void expiredEntriesAreHiddenAndPruned() {
        Entry expired = new Entry(incident("demo-expired"), Instant.now().minusSeconds(1));
        Entry current = new Entry(incident("demo-current"), Instant.now().plusSeconds(60));
        when(repository.read()).thenReturn(new Snapshot("current", List.of(expired, current)));

        List<Incident> visible = service.getAllIncidents();

        assertEquals(List.of("demo-sample-backup", "demo-sample-mail", "demo-current"),
                visible.stream().map(Incident::getId).toList());
        verify(repository).replace("current", List.of(current));
    }

    @Test
    void serviceRechecksQuotaAfterLosingAConcurrentWrite() {
        List<Entry> full = IntStream.range(0, DemoIncidentService.MAX_ACTIVE_INCIDENTS)
                .mapToObj(index -> new Entry(incident("demo-" + index), Instant.now().plusSeconds(60)))
                .toList();
        when(repository.read()).thenReturn(new Snapshot("before", full.subList(1, full.size())),
                new Snapshot("full", full));

        var failure = assertThrows(ResponseStatusException.class, () -> service.createIncident(incident("untrusted")));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, failure.getStatusCode());
        verify(repository).replace(eq("before"), any());
        verify(repository, never()).replace(eq("full"), any());
    }

    @Test
    void demoCreationUsesItsOwnIdAndGenericActor() {
        when(repository.read()).thenReturn(new Snapshot(null, List.of()));
        when(repository.replace(eq(null), any())).thenReturn(true);

        Incident created = service.createIncident(incident("untrusted"));

        assertTrue(created.getId().startsWith("demo-"));
        assertEquals("Demo visitor", created.getActivity().getFirst().actor());
    }

    private static Incident incident(String id) {
        return new Incident(id, "Sample", "Synthetic details", Severity.LOW, IncidentStatus.OPEN, "Sample group");
    }
}
