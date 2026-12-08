package com.golmok.application.port.in;

import com.golmok.domain.model.noise.NoiseDailyGrade;
import java.time.LocalDate;
import java.util.List;

public interface GradeNoiseUseCase {

  List<NoiseDailyGrade> gradeDay(LocalDate date);
}
