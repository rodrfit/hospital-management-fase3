package br.com.hospitalmanagement.agendamento.shared.api;

import br.com.hospitalmanagement.agendamento.appointment.application.InvalidAppointmentRequestException;
import br.com.hospitalmanagement.agendamento.shared.domain.ConflictException;
import br.com.hospitalmanagement.agendamento.shared.domain.ResourceNotFoundException;
import graphql.ErrorClassification;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.stereotype.Component;

@Component
public class GraphqlExceptionResolver extends DataFetcherExceptionResolverAdapter {

    @Override
    protected GraphQLError resolveToSingleError(Throwable exception, DataFetchingEnvironment environment) {
        if (exception instanceof ResourceNotFoundException) {
            return GraphqlErrorBuilder.newError(environment)
                    .message("Consultation not found")
                    .errorType(ErrorType.NOT_FOUND)
                    .build();
        }
        if (exception instanceof ConflictException) {
            return GraphqlErrorBuilder.newError(environment)
                    .message("The consultation conflicts with its current state")
                    .errorType(ConflictClassification.CONFLICT)
                    .build();
        }
        if (exception instanceof InvalidAppointmentRequestException) {
            return GraphqlErrorBuilder.newError(environment)
                    .message("The consultation request is invalid")
                    .errorType(ErrorType.BAD_REQUEST)
                    .build();
        }
        return null;
    }

    private enum ConflictClassification implements ErrorClassification {
        CONFLICT
    }
}
