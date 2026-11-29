package com.deividnn.paginaexpirada.exception;

import jakarta.faces.FacesException;
import jakarta.faces.application.NavigationHandler;
import jakarta.faces.application.ViewExpiredException;
import jakarta.faces.context.ExceptionHandler;
import jakarta.faces.context.ExceptionHandlerWrapper;
import jakarta.faces.context.FacesContext;
import jakarta.faces.event.ExceptionQueuedEvent;
import jakarta.faces.event.ExceptionQueuedEventContext;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Manipulador de exceções do Jakarta Faces que estende {@link ExceptionHandlerWrapper}
 * para interceptar especificamente {@link ViewExpiredException} (inclusive encapsulada como causa)
 * e redirecionar o usuário para {@code error.xhtml}.
 *
 * <p>Qualquer outra exceção não relacionada à expiração de view/sessão permanece na fila
 * e é delegada intacta ao manipulador encapsulado ({@code getWrapped().handle()}).</p>
 */
public class ViewExpiredExceptionHandler extends ExceptionHandlerWrapper {

    /**
     * Logger padrão da JVM ({@link java.util.logging.Logger}) utilizado para registrar
     * ocorrências de expiração de sessão/view nos logs do servidor (Tomcat).
     */
    private static final Logger LOGGER = Logger.getLogger(ViewExpiredExceptionHandler.class.getName());

    /**
     * Outcome de navegação JSF usado pelo {@link NavigationHandler}:
     * aponta para a view {@code error.xhtml} com {@code faces-redirect=true},
     * forçando redirecionamento HTTP/AJAX para {@code /pagina-expirada/error.jsf}.
     */
    static final String ERROR_OUTCOME = "error?faces-redirect=true";

    /**
     * Construtor que recebe o {@link ExceptionHandler} padrão do Jakarta Faces
     * e o repassa à superclasse {@link ExceptionHandlerWrapper}.
     *
     * @param wrapped manipulador de exceções original que será encapsulado.
     */
    public ViewExpiredExceptionHandler(ExceptionHandler wrapped) {
        super(wrapped);
    }

    /**
     * Percorre a fila de exceções não tratadas ({@link #getUnhandledExceptionQueuedEvents()}),
     * trata eventos cuja exceção seja {@link ViewExpiredException} redirecionando para
     * {@link #ERROR_OUTCOME} e remove o evento tratado da fila.
     *
     * <p>Ao final, delega o restante da fila ao manipulador padrão via {@code getWrapped().handle()}.</p>
     *
     * @throws FacesException caso o handler padrão propague alguma exceção não tratada.
     */
    @Override
    public void handle() throws FacesException {
        // Obtém iterador tipado sobre os eventos de exceção pendentes no ciclo de vida do Faces
        Iterator<ExceptionQueuedEvent> iterator = getUnhandledExceptionQueuedEvents().iterator();

        while (iterator.hasNext()) {
            // Próximo evento enfileirado e seu contexto com metadados da exceção
            ExceptionQueuedEvent event = iterator.next();
            ExceptionQueuedEventContext context = event.getContext();
            // Extrai o Throwable original do contexto (protegido contra contexto nulo)
            Throwable exception = context != null ? context.getException() : null;

            if (isViewExpiredException(exception)) {
                LOGGER.log(Level.INFO, "Sessão ou view expirada detectada. Redirecionando para página de erro.");
                // Recupera o FacesContext da requisição atual
                FacesContext facesContext = FacesContext.getCurrentInstance();
                try {
                    if (facesContext != null) {
                        // Obtém o NavigationHandler para acionar o redirecionamento (funciona em GET, POST e AJAX)
                        NavigationHandler navigationHandler = facesContext.getApplication().getNavigationHandler();
                        navigationHandler.handleNavigation(facesContext, null, ERROR_OUTCOME);
                        // Avança imediatamente o ciclo de vida do Faces para a fase Render Response
                        facesContext.renderResponse();
                    }
                } finally {
                    // Remove o evento da fila para evitar que o handler padrão relance a ViewExpiredException
                    iterator.remove();
                }
            }
        }

        // Delega quaisquer exceções restantes (não relacionadas à expiração) ao manipulador encapsulado
        getWrapped().handle();
    }

    /**
     * Verifica se o {@link Throwable} informado é uma {@link ViewExpiredException}
     * ou possui uma {@link ViewExpiredException} em sua cadeia de causas ({@link Throwable#getCause()}).
     *
     * @param throwable exceção raiz a ser inspecionada.
     * @return {@code true} se encontrar {@link ViewExpiredException} na cadeia; {@code false} caso contrário.
     */
    private boolean isViewExpiredException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof ViewExpiredException) {
                return true;
            }
            Throwable cause = current.getCause();
            // Proteção contra ciclos autorreferentes na cadeia de causas
            if (cause == current) {
                break;
            }
            current = cause;
        }
        return false;
    }
}
