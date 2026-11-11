package com.example.StartOrBenchAPI.injuries;

import com.example.StartOrBenchAPI.injuries.dto.InjuryDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InjuryServiceTest {

    @Mock private InjuryRepository repo;
    @InjectMocks private InjuryService service;

    @Test
    void updateInjuries_delegatesToTheRepository() {
        List<InjuryDto> rows = List.of(new InjuryDto(1L, UUID.randomUUID(), "Out", null, null, null));
        when(repo.upsertInjuries(rows)).thenReturn(1);

        assertThat(service.updateInjuries(rows)).isEqualTo(1);
        verify(repo).upsertInjuries(rows);
    }

    @Test
    void updateInjuries_isTransactional_soTheBatchIsAllOrNothing() throws NoSuchMethodException {
        assertThat(InjuryService.class.getMethod("updateInjuries", List.class).isAnnotationPresent(Transactional.class))
                .isTrue();
    }
}
