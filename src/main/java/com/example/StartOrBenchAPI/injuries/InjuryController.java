package com.example.StartOrBenchAPI.injuries;

import com.example.StartOrBenchAPI.injuries.dto.InjuryDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/injuries")
public class InjuryController {
    private final InjuryService service;

    public InjuryController(InjuryService service) {
        this.service = service;
    }

    @PostMapping("/batch")
    public ResponseEntity<Integer> postInjuriesBatch(
            @RequestBody @NotEmpty List<@Valid InjuryDto> injuries) {
        try {
            return ResponseEntity.ok(service.updateInjuries(injuries));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
