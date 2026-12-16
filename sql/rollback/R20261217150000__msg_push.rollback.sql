-- 回滚：V20261216210000__msg_push
DELETE FROM yc_sys_config WHERE config_key IN ('msg.push.enabled', 'msg.push.wecom.webhook');
