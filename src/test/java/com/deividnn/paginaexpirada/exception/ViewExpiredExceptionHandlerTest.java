package com.deividnn.paginaexpirada.exception;

import jakarta.faces.FacesException;
import jakarta.faces.application.Application;
import jakarta.faces.application.NavigationHandler;
import jakarta.faces.application.ViewExpiredException;
import jakarta.faces.context.ExceptionHandler;
import jakarta.faces.context.FacesContext;
import jakarta.faces.event.ExceptionQueuedEvent;
import jakarta.faces.event.ExceptionQueuedEventContext;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ViewExpiredExceptionHandlerTest {

    @Mock
    private ExceptionHandler wrappedHandler;

    @Mock
    private FacesContext facesContext;

    @Mock
    private Application application;

    @Mock
    private NavigationHandler navigationHandler;

    @Test
    void shouldRedirectToErrorPageWhenViewExpiredExceptionOccurs() {
        List<ExceptionQueuedEvent> events = new ArrayList<>();
        events.add(createQueuedEvent(new ViewExpiredException("View expirada", "/index.xhtml")));

        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(events);
        when(facesContext.getApplication()).thenReturn(application);
        when(application.getNavigationHandler()).thenReturn(navigationHandler);

        ViewExpiredExceptionHandler handler = new ViewExpiredExceptionHandler(wrappedHandler);

        try (MockedStatic<FacesContext> mockedFacesContext = mockStatic(FacesContext.class)) {
            mockedFacesContext.when(FacesContext::getCurrentInstance).thenReturn(facesContext);

            handler.handle();
        }

        assertTrue(events.isEmpty(), "Evento ViewExpiredException deve ser removido da fila após tratamento");
        verify(navigationHandler).handleNavigation(facesContext, null, ViewExpiredExceptionHandler.ERROR_OUTCOME);
        verify(facesContext).renderResponse();
        verify(wrappedHandler).handle();
    }

    @Test
    void shouldRedirectWhenViewExpiredExceptionIsWrappedInFacesException() {
        List<ExceptionQueuedEvent> events = new ArrayList<>();
        events.add(createQueuedEvent(new FacesException(new ViewExpiredException("Sessão expirada"))));

        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(events);
        when(facesContext.getApplication()).thenReturn(application);
        when(application.getNavigationHandler()).thenReturn(navigationHandler);

        ViewExpiredExceptionHandler handler = new ViewExpiredExceptionHandler(wrappedHandler);

        try (MockedStatic<FacesContext> mockedFacesContext = mockStatic(FacesContext.class)) {
            mockedFacesContext.when(FacesContext::getCurrentInstance).thenReturn(facesContext);

            handler.handle();
        }

        assertTrue(events.isEmpty());
        verify(navigationHandler).handleNavigation(facesContext, null, ViewExpiredExceptionHandler.ERROR_OUTCOME);
        verify(facesContext).renderResponse();
        verify(wrappedHandler).handle();
    }

    @Test
    void shouldDelegateNonViewExpiredExceptionWithoutRedirecting() {
        List<ExceptionQueuedEvent> events = new ArrayList<>();
        events.add(createQueuedEvent(new IllegalStateException("Erro genérico")));

        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(events);

        ViewExpiredExceptionHandler handler = new ViewExpiredExceptionHandler(wrappedHandler);

        try (MockedStatic<FacesContext> mockedFacesContext = mockStatic(FacesContext.class)) {
            mockedFacesContext.when(FacesContext::getCurrentInstance).thenReturn(facesContext);

            handler.handle();
        }

        assertEquals(1, events.size(), "Outras exceções devem permanecer na fila para o handler padrão");
        verify(navigationHandler, never()).handleNavigation(facesContext, null, ViewExpiredExceptionHandler.ERROR_OUTCOME);
        verify(facesContext, never()).renderResponse();
        verify(wrappedHandler).handle();
    }

    @Test
    void shouldDelegateWhenNoUnhandledExceptionsExist() {
        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(new ArrayList<>());

        ViewExpiredExceptionHandler handler = new ViewExpiredExceptionHandler(wrappedHandler);
        handler.handle();

        verify(wrappedHandler).handle();
    }

    private ExceptionQueuedEvent createQueuedEvent(Throwable throwable) {
        ExceptionQueuedEventContext eventContext = mock(ExceptionQueuedEventContext.class);
        when(eventContext.getException()).thenReturn(throwable);

        ExceptionQueuedEvent event = mock(ExceptionQueuedEvent.class);
        when(event.getContext()).thenReturn(eventContext);
        return event;
    }
}
