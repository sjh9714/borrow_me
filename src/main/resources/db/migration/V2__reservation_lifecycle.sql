-- Preserve existing products and reservations while introducing the complete rental lifecycle.

ALTER TABLE products
    ADD COLUMN archived_at DATETIME(6) NULL;

UPDATE products
SET total_quantity = COALESCE(total_quantity, 0),
    available_quantity = COALESCE(available_quantity, COALESCE(total_quantity, 0));

UPDATE reservations
SET status = CASE status
    WHEN 'PENDING' THEN 'REQUESTED'
    WHEN 'CONFIRMED' THEN 'APPROVED'
    WHEN 'COMPLETED' THEN 'BORROWED'
    WHEN 'RETURNED' THEN 'RETURNED'
    WHEN 'CANCELED' THEN 'CANCELED'
    WHEN 'REQUESTED' THEN 'REQUESTED'
    WHEN 'APPROVED' THEN 'APPROVED'
    WHEN 'BORROWED' THEN 'BORROWED'
    WHEN 'REJECTED' THEN 'REJECTED'
    ELSE 'REQUESTED'
END;

CREATE TABLE reservation_transitions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    reservation_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32) NOT NULL,
    action VARCHAR(32) NOT NULL,
    event_key VARCHAR(64) NOT NULL,
    reason VARCHAR(500),
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_reservation_transition_event (reservation_id, event_key),
    KEY idx_reservation_transitions_actor (actor_id),
    CONSTRAINT fk_reservation_transitions_reservation
        FOREIGN KEY (reservation_id) REFERENCES reservations (id),
    CONSTRAINT fk_reservation_transitions_actor
        FOREIGN KEY (actor_id) REFERENCES `user` (id)
) ENGINE=InnoDB;

INSERT INTO reservation_transitions (
    reservation_id,
    actor_id,
    from_status,
    to_status,
    action,
    event_key,
    reason,
    created_at
)
SELECT
    id,
    user_id,
    NULL,
    status,
    'MIGRATED',
    'MIGRATED',
    '기존 대여 데이터를 V2 상태로 이관',
    COALESCE(updated_at, created_at, CURRENT_TIMESTAMP(6))
FROM reservations;

ALTER TABLE notification ADD COLUMN reservation_id BIGINT NULL;
ALTER TABLE notification ADD COLUMN reservation_event_key VARCHAR(64) NULL;
CREATE UNIQUE INDEX uk_notification_reservation_event
    ON notification (reservation_id, reservation_event_key);
CREATE INDEX idx_notification_reservation ON notification (reservation_id);
ALTER TABLE notification ADD CONSTRAINT fk_notification_reservation
    FOREIGN KEY (reservation_id) REFERENCES reservations (id);
