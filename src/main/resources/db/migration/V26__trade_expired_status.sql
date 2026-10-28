-- A pending trade can now expire (after its TTL, or once one of its assets is locked by a started game).
alter table trade_requests drop constraint if exists chk_trade_status;
alter table trade_requests
    add constraint chk_trade_status
        check (status in ('PENDING', 'ACCEPTED', 'DECLINED', 'CANCELLED', 'REVERSED', 'EXPIRED'));
