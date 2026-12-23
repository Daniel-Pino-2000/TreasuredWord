-- The ESV API key's limits for every reader together (#377): 5,000 queries a day, 1,000 an hour
-- and 60 a minute. One row per UTC minute in which the server asked Crossway for anything, with
-- how many times: no chapter, search words, user or IP, and never any ESV text. Rows older than a
-- day are deleted by the retention cleanup, so the table holds at most 1,440 rows.
CREATE TABLE esv_usage (
    minute TIMESTAMP NOT NULL PRIMARY KEY,
    count INTEGER NOT NULL
);
