package com.deividnn.paginaexpirada.exception;

import jakarta.faces.context.ExceptionHandler;
import jakarta.faces.context.ExceptionHandlerFactory;

/**
 * Fábrica customizada registrada em {@code WEB-INF/faces-config.xml} que estende
 * {@link ExceptionHandlerFactory} do Jakarta Faces.
 *
 * <p>Sua responsabilidade é interceptar a criação do manipulador de exceções padrão do framework
 * e envolvê-lo (padrão Decorator/Wrapper) com {@link ViewExpiredExceptionHandler}.</p>
 */
public class ViewExpiredExceptionHandlerFactory extends ExceptionHandlerFactory {

    /**
     * Construtor exigido pela especificação do Jakarta Faces para encadeamento de factories.
     *
     * @param wrapped instância original de {@link ExceptionHandlerFactory} fornecida pelo container/Mojarra,
     *                delegada à superclasse via {@code super(wrapped)} e acessível por {@link #getWrapped()}.
     */
    public ViewExpiredExceptionHandlerFactory(ExceptionHandlerFactory wrapped) {
        super(wrapped);
    }

    /**
     * Cria e retorna uma nova instância de {@link ViewExpiredExceptionHandler} envolvendo
     * o {@link ExceptionHandler} retornado pela factory encapsulada ({@code getWrapped()}).
     *
     * @return manipulador de exceções pronto para interceptar {@code ViewExpiredException}
     *         e delegar as demais exceções ao handler padrão.
     */
    @Override
    public ExceptionHandler getExceptionHandler() {
        return new ViewExpiredExceptionHandler(getWrapped().getExceptionHandler());
    }
}
