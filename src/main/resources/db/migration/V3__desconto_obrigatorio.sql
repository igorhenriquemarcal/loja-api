-- =====================================================================
-- V3: o desconto da venda passa a ser obrigatório (zero quando não tem).
--
-- Quando o desconto foi criado, o ddl-auto: update acrescentou a coluna e deixou
-- as vendas antigas com NULL. O Java precisava de um remendo (getDesconto tratava null).
-- Agora o próprio banco garante: nunca mais NULL.
-- =====================================================================

-- 1. corrige os dados que já existem (sem isso, o NOT NULL abaixo falharia)
UPDATE venda SET desconto = 0 WHERE desconto IS NULL;

-- 2. venda nova sem desconto informado já nasce com 0
ALTER TABLE venda ALTER COLUMN desconto SET DEFAULT 0;

-- 3. daqui em diante, NULL é recusado
ALTER TABLE venda ALTER COLUMN desconto SET NOT NULL;
