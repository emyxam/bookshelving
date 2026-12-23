package com.example.stephenking.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Enveloppe générique de l'API : { "data": ... }. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ApiResponse<T>(T data) {
}
