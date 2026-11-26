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
 * Manipulador de exceções do Jakarta Faces que intercepta {@link ViewExpiredException}
 * e redireciona o usuário para a página {@code error.xhtml}.
 * Demais exceções são preservadas e delegadas ao handler padrão.
 */
public class ViewExpiredExceptionHandler extends ExceptionHandlerWrapper {

    private static final Logger LOGGER = Logger.getLogger(ViewExpiredExceptionHandler.class.getName());
    static final String ERROR_OUTCOME = "error?faces-redirect=true";

    public ViewExpiredExceptionHandler(ExceptionHandler wrapped) {
        super(wrapped);
    }

    @Override
    public void handle() throws FacesException {
        Iterator<ExceptionQueuedEvent> iterator = getUnhandledExceptionQueuedEvents().iterator();

        while (iterator.hasNext()) {
            ExceptionQueuedEvent event = iterator.next();
            ExceptionQueuedEventContext context = event.getContext();
            Throwable exception = context != null ? context.getException() : null;

            if (isViewExpiredException(exception)) {
                LOGGER.log(Level.INFO, "Sessão ou view expirada detectada. Redirecionando para página de erro.");
                FacesContext facesContext = FacesContext.getCurrentInstance();
                try {
                    if (facesContext != null) {
                        NavigationHandler navigationHandler = facesContext.getApplication().getNavigationHandler();
                        navigationHandler.handleNavigation(facesContext, null, ERROR_OUTCOME);
                        facesContext.renderResponse();
                    }
                } finally {
                    iterator.remove();
                }
            }
        }

        getWrapped().handle();
    }

    private boolean isViewExpiredException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof ViewExpiredException) {
                return true;
            }
            Throwable cause = current.getCause();
            if (cause == current) {
                break;
            }
            current = cause;
        }
        return false;
    }
}
