ALTER TABLE disease_prediction
  ADD COLUMN image_data bytea,
  ADD COLUMN image_filename varchar(255),
  ADD COLUMN image_content_type varchar(100);
