package com.golmok.adapter.in.web.openapi;

import com.golmok.adapter.in.web.ApiErrorCode;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ApiErrors {

  ApiErrorCode[] value();
}
