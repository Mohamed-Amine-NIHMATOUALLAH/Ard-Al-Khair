ALTER TABLE disease_prediction
  ADD COLUMN human_decision varchar(20),
  ADD COLUMN human_note varchar(2000),
  ADD COLUMN human_confirmed_at timestamptz;
