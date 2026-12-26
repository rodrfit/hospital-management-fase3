CREATE UNIQUE INDEX uq_identity_users_username_ci
    ON identity_users (LOWER(username));
