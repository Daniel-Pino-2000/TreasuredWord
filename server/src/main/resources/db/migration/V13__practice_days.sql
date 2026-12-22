-- The Memorize streak synced with the account (#462): one row per day the person passed today's
-- verse (#502), as the phone's own calendar date. A set of days merges across devices by union,
-- so there are no conflicts; the streak is worked out from it on the phone. Only the last ~400
-- days are kept (older rows are deleted on push), enough for any streak the app shows.
CREATE TABLE practice_days (
    user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    day DATE NOT NULL,
    PRIMARY KEY (user_id, day)
);
