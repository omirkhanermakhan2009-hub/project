package kz.ums.exception;

import java.sql.SQLException;

/** Непроверяемая обёртка над SQLException: ошибку базы нельзя «починить» на месте, поэтому unchecked. */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message, SQLException cause) {
        super(message, cause);
    }
}
