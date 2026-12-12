package com.golmok.application.port.in;

import java.util.Collection;
import java.util.Map;

public interface GetCouncilNamesUseCase {

  Map<String, String> displayNames(Collection<String> publicCodes);
}
