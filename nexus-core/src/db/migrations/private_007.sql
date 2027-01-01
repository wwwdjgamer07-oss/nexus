-- Stickers and GIFs that the user made or kept. Sealed: they can show faces, and say who sent them.
CREATE TABLE stickers (
    id       BLOB    PRIMARY KEY NOT NULL CHECK (length(id) = 32), -- keyed hash, so nothing is kept twice
    animated INTEGER NOT NULL CHECK (animated IN (0, 1)),
    gif      INTEGER NOT NULL CHECK (gif IN (0, 1)), -- shown among the GIFs
    custom   INTEGER NOT NULL CHECK (custom IN (0, 1)), -- made here, not received
    added_at INTEGER NOT NULL,
    content  BLOB    NOT NULL -- sealed WebP
) STRICT;
