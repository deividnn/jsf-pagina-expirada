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

/**
 * Testes unitários para {@link ViewExpiredExceptionHandler}.
 * Cobre redirecionamento de {@link ViewExpiredException} direta ou encapsulada,
 * preservação de outras exceções e delegação com fila vazia.
 */
@ExtendWith(MockitoExtension.class)
class ViewExpiredExceptionHandlerTest {

    /** Mock do handler padrão encapsulado pelo ViewExpiredExceptionHandler. */
    @Mock
    private ExceptionHandler wrappedHandler;

    /** Mock do contexto Faces ativo durante a requisição. */
    @Mock
    private FacesContext facesContext;

    /** Mock da instância Application do Jakarta Faces. */
    @Mock
    private Application application;

    /** Mock do NavigationHandler responsável pelo redirecionamento de páginas. */
    @Mock
    private NavigationHandler navigationHandler;

    /**
     * Garante que, ao ocorrer uma {@link ViewExpiredException} direta na fila,
     * o handler redireciona para {@code error?faces-redirect=true}, chama {@code renderResponse()},
     * remove o evento da fila e delega ao handler pai.
     */
    @Test
    void shouldRedirectToErrorPageWhenViewExpiredExceptionOccurs() {
        List<ExceptionQueuedEvent> events = new ArrayList<>();
        events.add(createQueuedEvent(new ViewExpiredException("View expirada", "/index.xhtml")));

        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(events);
        when(facesContext.getApplication()).thenReturn(application);
        when(application.getNavigationHandler()).thenReturn(navigationHandler);

        ViewExpiredExceptionHandler handler = new ViewExpiredExceptionHandler(wrappedHandler);

        // Mocka o método estático FacesContext.getCurrentInstance() dentro do bloco try-with-resources
        try (MockedStatic<FacesContext> mockedFacesContext = mockStatic(FacesContext.class)) {
            mockedFacesContext.when(FacesContext::getCurrentInstance).thenReturn(facesContext);

            handler.handle();
        }

        assertTrue(events.isEmpty(), "Evento ViewExpiredException deve ser removido da fila após tratamento");
        verify(navigationHandler).handleNavigation(facesContext, null, ViewExpiredExceptionHandler.ERROR_OUTCOME);
        verify(facesContext).renderResponse();
        verify(wrappedHandler).handle();
    }

    /**
     * Garante que uma {@link ViewExpiredException} encapsulada dentro de uma {@link FacesException}
     * também é identificada pela inspeção da cadeia de causas e tratada com redirecionamento.
     */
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

    /**
     * Garante que exceções não relacionadas à expiração de view (ex.: {@link IllegalStateException})
     * não acionam redirecionamento e permanecem na fila para o handler padrão tratar.
     */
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

    /**
     * Garante que, quando não há exceções pendentes na fila, o handler apenas delega
     * normalmente para {@code wrappedHandler.handle()}.
     */
    @Test
    void shouldDelegateWhenNoUnhandledExceptionsExist() {
        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(new ArrayList<>());

        ViewExpiredExceptionHandler handler = new ViewExpiredExceptionHandler(wrappedHandler);
        handler.handle();

        verify(wrappedHandler).handle();
    }

    /**
     * Método auxiliar que cria um {@link ExceptionQueuedEvent} mockado contendo
     * um {@link ExceptionQueuedEventContext} com a exceção informada.
     *
     * @param throwable exceção a ser retornada pelo contexto do evento.
     * @return evento mockado pronto para inserção na fila de exceções.
     */
    private ExceptionQueuedEvent createQueuedEvent(Throwable throwable) {
        ExceptionQueuedEventContext eventContext = mock(ExceptionQueuedEventContext.class);
        when(eventContext.getException()).thenReturn(throwable);

        ExceptionQueuedEvent event = mock(ExceptionQueuedEvent.class);
        when(event.getContext()).thenReturn(eventContext);
        return event;
    }
}
