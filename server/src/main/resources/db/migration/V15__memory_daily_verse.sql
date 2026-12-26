-- One verse due a day (#583): a passage remembers the last day it was picked as "today's verse"
-- (#502), in the phone's own calendar, and whether it has passed a game since. A daily verse
-- not passed on its day stays due until it is, on every device. They travel with the progress
-- but merge on their own (docs/api_contract.md decision 23): the later day wins, and on the same
-- day a pass wins. A write without a daily_day (an app from before #583) leaves them as they are.
ALTER TABLE memory_verses ADD COLUMN daily_day DATE NULL;
ALTER TABLE memory_verses ADD COLUMN daily_passed BOOLEAN NOT NULL DEFAULT FALSE;
