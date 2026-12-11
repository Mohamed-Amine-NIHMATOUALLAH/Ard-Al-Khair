# Model card — TimesFM 2.5 irrigation engine

- Checkpoint: `google/timesfm-2.5-200m-pytorch`
- Immutable revision: `1d952420fba87f3c6dee4f240de0f1a0fbc790e3`
- Parameters: 231,289,280
- Input context: 512 consecutive daily regional observations
- Horizons: 24, 48 and 72 hours
- Execution: zero-shot PyTorch CPU inference; weights must match the shipped SHA-256 manifest
- Scientific contract: frozen A06 protocol and `a07.v1`

The model forecasts regional SMAP-scale soil moisture. It is not a parcel sensor,
does not establish calibrated probabilistic coverage, and does not issue
automatic irrigation commands. The FAO-56 water-balance and recommendation
components require explicit agronomic inputs and retain abstention when inputs
are missing or unqualified. The A08.0 source audit reports 0 of 512 qualified
daily observations and no trusted weather issue time; this release is not
agriculturally operationally validated.
