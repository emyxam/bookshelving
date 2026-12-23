package com.example.stephenking.web;

import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.client.RestClientException;

/** L'API distante est indisponible ou trop lente : page d'erreur lisible pour les pages HTML. */
@ControllerAdvice(assignableTypes = BookController.class)
public class ApiErrorAdvice {

    @ExceptionHandler(RestClientException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public String apiError(RestClientException e, Model model) {
        model.addAttribute("message", e.getMessage());
        return "error/api";
    }
}
