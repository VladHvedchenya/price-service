CREATE TABLE price_observations (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    symbol TEXT NOT NULL,
    price NUMERIC NOT NULL,
    fetched_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_price_observations_symbol_fetched_at
    ON price_observations (symbol, fetched_at DESC, id DESC);
