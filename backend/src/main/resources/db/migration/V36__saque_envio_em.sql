-- Hora em que o envio do resgate foi reservado (status ENVIANDO). A conferência só passa para a equipe um envio
-- reservado há mais de 10 minutos, contados desta hora (não da hora do pedido de resgate).
ALTER TABLE solicitacoes_saque ADD COLUMN IF NOT EXISTS envio_em BIGINT;
