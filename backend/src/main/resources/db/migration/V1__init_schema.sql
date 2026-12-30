-- Café Aurora — esquema inicial

create table products (
    id          bigserial primary key,
    name        varchar(150)   not null,
    slug        varchar(180)   not null unique,
    description text           not null,
    origin      varchar(120)   not null,
    roast       varchar(40)    not null,
    notes       varchar(255)   not null,
    price       numeric(10, 2) not null check (price > 0),
    image_url   varchar(500)   not null,
    stock       integer        not null check (stock >= 0),
    active      boolean        not null default true,
    created_at  timestamptz    not null default now()
);

create table orders (
    id               uuid           primary key,
    customer_name    varchar(150)   not null,
    customer_email   varchar(180)   not null,
    shipping_address varchar(500)   not null,
    status           varchar(20)    not null,
    total_amount     numeric(12, 2) not null,
    created_at       timestamptz    not null,
    updated_at       timestamptz    not null
);

create table order_items (
    id           bigserial      primary key,
    order_id     uuid           not null references orders (id) on delete cascade,
    product_id   bigint         not null references products (id),
    product_name varchar(150)   not null,
    unit_price   numeric(10, 2) not null,
    quantity     integer        not null check (quantity > 0),
    subtotal     numeric(12, 2) not null
);

create index idx_order_items_order_id on order_items (order_id);

create table payment_transactions (
    id               uuid           primary key,
    order_id         uuid           not null references orders (id),
    amount           numeric(12, 2) not null,
    status           varchar(20)    not null,
    method           varchar(20)    not null,
    gateway_provider varchar(30)    not null,
    external_id      varchar(120)   unique,
    qr_code          text,
    checkout_url     varchar(500),
    metadata         jsonb,
    created_at       timestamptz    not null,
    updated_at       timestamptz    not null,
    paid_at          timestamptz
);

create index idx_payment_transactions_order_id on payment_transactions (order_id);
create index idx_payment_transactions_status on payment_transactions (status);
create index idx_payment_transactions_created_at on payment_transactions (created_at desc);

create table webhook_events (
    id             bigserial    primary key,
    event_id       varchar(150) not null unique,
    transaction_id uuid,
    external_id    varchar(120),
    status         varchar(30)  not null,
    payload        jsonb,
    processed_at   timestamptz  not null default now()
);

create index idx_webhook_events_transaction_id on webhook_events (transaction_id);
