-- Historical rows are labeled gpt-5-mini. That may not match the AI_MODEL that produced them.
ALTER TABLE idea_chat_turn ADD COLUMN model text;

UPDATE idea_chat_turn SET model = 'gpt-5-mini' WHERE model IS NULL;

ALTER TABLE idea_chat_turn ALTER COLUMN model SET NOT NULL;
