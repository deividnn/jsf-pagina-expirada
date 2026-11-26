package com.deividnn.paginaexpirada.exception;

import jakarta.faces.context.ExceptionHandler;
import jakarta.faces.context.ExceptionHandlerFactory;

/**
 * Factory responsável por instanciar o {@link ViewExpiredExceptionHandler}
 * envolvendo o manipulador de exceções padrão do Jakarta Faces.
 */
public class ViewExpiredExceptionHandlerFactory extends ExceptionHandlerFactory {

    public ViewExpiredExceptionHandlerFactory(ExceptionHandlerFactory wrapped) {
        super(wrapped);
    }

    @Override
    public ExceptionHandler getExceptionHandler() {
        return new ViewExpiredExceptionHandler(getWrapped().getExceptionHandler());
    }
}
