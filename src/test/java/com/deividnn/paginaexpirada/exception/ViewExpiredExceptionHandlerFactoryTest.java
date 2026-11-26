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

@ExtendWith(MockitoExtension.class)
class ViewExpiredExceptionHandlerFactoryTest {

    @Mock
    private ExceptionHandlerFactory parentFactory;

    @Mock
    private ExceptionHandler parentHandler;

    @Test
    void shouldCreateViewExpiredExceptionHandlerWrappingParentHandler() {
        when(parentFactory.getExceptionHandler()).thenReturn(parentHandler);

        ViewExpiredExceptionHandlerFactory factory = new ViewExpiredExceptionHandlerFactory(parentFactory);
        ExceptionHandler result = factory.getExceptionHandler();

        ViewExpiredExceptionHandler handler = assertInstanceOf(ViewExpiredExceptionHandler.class, result);
        assertSame(parentHandler, handler.getWrapped());
        verify(parentFactory).getExceptionHandler();
    }
}
