package com.golmok.application.port.out;

import com.golmok.domain.model.noise.NoiseDailyGrade;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface NoiseGradeRepositoryPort {

  boolean insertIfAbsent(NoiseDailyGrade grade);

  Optional<NoiseDailyGrade> find(long alleyId, LocalDate gradeDate);

  List<NoiseDailyGrade> findByAlley(long alleyId, LocalDate from, LocalDate to);
}
