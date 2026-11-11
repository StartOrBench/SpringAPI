package com.example.StartOrBenchAPI.injuries;

import com.example.StartOrBenchAPI.injuries.dto.InjuryDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class InjuryService {
    private final InjuryRepository repo;

    public InjuryService(InjuryRepository repo)
    {
        this.repo = repo;
    }

    /** Upserts the injury batch all-or-nothing, so one bad row (e.g. an unknown player) writes nothing. */
    @Transactional
    public int updateInjuries(List<InjuryDto> injuries)
    {
        return repo.upsertInjuries(injuries);
    }
}
