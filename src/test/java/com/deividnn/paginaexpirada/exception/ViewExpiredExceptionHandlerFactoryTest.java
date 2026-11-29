package com.deividnn.paginaexpirada.exception;

import jakarta.faces.context.ExceptionHandler;
import jakarta.faces.context.ExceptionHandlerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários para {@link ViewExpiredExceptionHandlerFactory}.
 * Utiliza JUnit Jupiter com {@link MockitoExtension} para inicializar automaticamente os mocks.
 */
@ExtendWith(MockitoExtension.class)
class ViewExpiredExceptionHandlerFactoryTest {

    /** Mock da factory pai do Jakarta Faces encapsulada pela nossa factory. */
    @Mock
    private ExceptionHandlerFactory parentFactory;

    /** Mock do handler padrão retornado pela factory pai. */
    @Mock
    private ExceptionHandler parentHandler;

    /**
     * Valida que {@link ViewExpiredExceptionHandlerFactory#getExceptionHandler()} cria
     * um {@link ViewExpiredExceptionHandler} envolvendo exatamente a instância de
     * {@link ExceptionHandler} retornada pela factory pai.
     */
    @Test
    void shouldCreateViewExpiredExceptionHandlerWrappingParentHandler() {
        // Configura o mock da factory pai para devolver parentHandler
        when(parentFactory.getExceptionHandler()).thenReturn(parentHandler);

        // Executa a criação do handler através da factory sob teste
        ViewExpiredExceptionHandlerFactory factory = new ViewExpiredExceptionHandlerFactory(parentFactory);
        ExceptionHandler result = factory.getExceptionHandler();

        // Garante o tipo retornado, o encapsulamento correto e a delegação à factory pai
        ViewExpiredExceptionHandler handler = assertInstanceOf(ViewExpiredExceptionHandler.class, result);
        assertSame(parentHandler, handler.getWrapped());
        verify(parentFactory).getExceptionHandler();
    }
}
