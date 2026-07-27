CREATE TABLE users (
    id varchar(255) NOT NULL,
    username varchar(255) NOT NULL,
    password varchar(255) NOT NULL,
    email varchar(255) NOT NULL,
    phone varchar(255) NOT NULL,
    first_name varchar(255) NOT NULL,
    last_name varchar(255) NOT NULL,
    password_changed_at timestamp(6) NOT NULL,
    role varchar(255) NOT NULL,
    CONSTRAINT users_pkey PRIMARY KEY (id),
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_phone UNIQUE (phone)
);

CREATE TABLE advocate_profiles (
    id varchar(255) NOT NULL,
    user_id varchar(255),
    gender varchar(255),
    category varchar(255),
    law_firm varchar(255),
    county varchar(255),
    address varchar(255),
    postal_address varchar(255),
    experience integer,
    bio text,
    profile_picture varchar(255),
    practicing_certificate varchar(255),
    CONSTRAINT advocate_profiles_pkey PRIMARY KEY (id),
    CONSTRAINT uk_advocate_profiles_user_id UNIQUE (user_id),
    CONSTRAINT advocate_profiles_user_id_fkey
        FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE client_profiles (
    id varchar(255) NOT NULL,
    user_id varchar(255),
    gender varchar(255),
    county varchar(255),
    address varchar(255),
    postal_address varchar(255),
    profile_picture varchar(255),
    CONSTRAINT client_profiles_pkey PRIMARY KEY (id),
    CONSTRAINT uk_client_profiles_user_id UNIQUE (user_id),
    CONSTRAINT client_profiles_user_id_fkey
        FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE representation_requests (
    id varchar(255) NOT NULL,
    client_id varchar(255) NOT NULL,
    advocate_id varchar(255) NOT NULL,
    first_name varchar(255) NOT NULL,
    last_name varchar(255) NOT NULL,
    client_role varchar(255) NOT NULL,
    case_description text NOT NULL,
    status varchar(255) NOT NULL,
    requested_at timestamp(6) NOT NULL,
    CONSTRAINT representation_requests_pkey PRIMARY KEY (id),
    CONSTRAINT representation_requests_client_id_fkey
        FOREIGN KEY (client_id) REFERENCES users (id),
    CONSTRAINT representation_requests_advocate_id_fkey
        FOREIGN KEY (advocate_id) REFERENCES users (id)
);

CREATE TABLE legal_cases (
    id varchar(255) NOT NULL,
    advocate_id varchar(255) NOT NULL,
    client_id varchar(255),
    case_name varchar(255) NOT NULL,
    case_number varchar(255) NOT NULL,
    client_role varchar(255) NOT NULL,
    case_description text NOT NULL,
    status varchar(255) NOT NULL,
    date_launched timestamp(6) NOT NULL,
    CONSTRAINT legal_cases_pkey PRIMARY KEY (id),
    CONSTRAINT uk_legal_cases_case_number UNIQUE (case_number),
    CONSTRAINT legal_cases_advocate_id_fkey
        FOREIGN KEY (advocate_id) REFERENCES users (id),
    CONSTRAINT legal_cases_client_id_fkey
        FOREIGN KEY (client_id) REFERENCES users (id)
);

CREATE TABLE case_updates (
    id varchar(255) NOT NULL,
    case_id varchar(255) NOT NULL,
    title varchar(255) NOT NULL,
    description text NOT NULL,
    created_at timestamp(6) NOT NULL,
    CONSTRAINT case_updates_pkey PRIMARY KEY (id),
    CONSTRAINT case_updates_case_id_fkey
        FOREIGN KEY (case_id) REFERENCES legal_cases (id)
);

CREATE TABLE case_update_documents (
    id varchar(255) NOT NULL,
    case_update_id varchar(255) NOT NULL,
    document_url varchar(255) NOT NULL,
    document_name varchar(255),
    CONSTRAINT case_update_documents_pkey PRIMARY KEY (id),
    CONSTRAINT case_update_documents_case_update_id_fkey
        FOREIGN KEY (case_update_id) REFERENCES case_updates (id)
);

CREATE TABLE chat_messages (
    id varchar(255) NOT NULL,
    conversation_id varchar(255) NOT NULL,
    sender_id varchar(255) NOT NULL,
    receiver_id varchar(255) NOT NULL,
    content text NOT NULL,
    sent_at timestamp(6) NOT NULL,
    is_read boolean NOT NULL,
    CONSTRAINT chat_messages_pkey PRIMARY KEY (id),
    CONSTRAINT chat_messages_sender_id_fkey
        FOREIGN KEY (sender_id) REFERENCES users (id),
    CONSTRAINT chat_messages_receiver_id_fkey
        FOREIGN KEY (receiver_id) REFERENCES users (id)
);

CREATE TABLE refresh_tokens (
    id varchar(255) NOT NULL,
    token varchar(512) NOT NULL,
    user_id varchar(255) NOT NULL,
    created_at timestamp(6) NOT NULL,
    expires_at timestamp(6) NOT NULL,
    revoked boolean NOT NULL,
    revoked_at timestamp(6),
    CONSTRAINT refresh_tokens_pkey PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_token UNIQUE (token),
    CONSTRAINT refresh_tokens_user_id_fkey
        FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE password_reset_tokens (
    id varchar(255) NOT NULL,
    token_hash varchar(128) NOT NULL,
    expires_at timestamp(6) NOT NULL,
    used_at timestamp(6),
    created_at timestamp(6) NOT NULL,
    request_ip varchar(255),
    user_id varchar(255) NOT NULL,
    CONSTRAINT password_reset_tokens_pkey PRIMARY KEY (id),
    CONSTRAINT uk_password_reset_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT password_reset_tokens_user_id_fkey
        FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE blacklisted_tokens (
    id bigint GENERATED BY DEFAULT AS IDENTITY,
    token varchar(512) NOT NULL,
    expires_at timestamp(6) NOT NULL,
    CONSTRAINT blacklisted_tokens_pkey PRIMARY KEY (id),
    CONSTRAINT uk_blacklisted_tokens_token UNIQUE (token)
);

CREATE INDEX idx_conversation_id
    ON chat_messages (conversation_id);

CREATE INDEX idx_sender_id
    ON chat_messages (sender_id);

CREATE INDEX idx_receiver_id
    ON chat_messages (receiver_id);

CREATE INDEX idx_chat_messages_conversation_sent_at_id
    ON chat_messages (conversation_id, sent_at DESC, id DESC);

CREATE INDEX idx_chat_messages_sender_sent_at
    ON chat_messages (sender_id, sent_at DESC);

CREATE INDEX idx_chat_messages_receiver_sent_at
    ON chat_messages (receiver_id, sent_at DESC);

CREATE INDEX idx_chat_messages_unread_receiver_conversation
    ON chat_messages (receiver_id, conversation_id)
    WHERE is_read = false;

CREATE INDEX idx_advocate_profiles_user_id
    ON advocate_profiles (user_id);

CREATE INDEX idx_client_profiles_user_id
    ON client_profiles (user_id);

CREATE INDEX idx_representation_requests_client_id
    ON representation_requests (client_id);

CREATE INDEX idx_representation_requests_advocate_id
    ON representation_requests (advocate_id);

CREATE INDEX idx_legal_cases_advocate_id
    ON legal_cases (advocate_id);

CREATE INDEX idx_legal_cases_client_id
    ON legal_cases (client_id);

CREATE INDEX idx_case_updates_case_id
    ON case_updates (case_id);

CREATE INDEX idx_case_update_documents_case_update_id
    ON case_update_documents (case_update_id);

CREATE INDEX idx_refresh_tokens_user_id
    ON refresh_tokens (user_id);

CREATE INDEX idx_password_reset_tokens_user_id
    ON password_reset_tokens (user_id);
