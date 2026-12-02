-- =====================================================================
-- V2: as colunas de enum viram texto comum (VARCHAR) com uma lista de valores permitidos (CHECK).
--
-- Por quê? Antes do Flyway, o Hibernate criou essas colunas com o tipo ENUM(...) do H2,
-- que não existe do mesmo jeito no PostgreSQL. VARCHAR + CHECK funciona nos dois.
-- No banco antigo, "SET DATA TYPE" converte ENUM -> VARCHAR mantendo os valores.
-- Num banco novo (que rodou o V1), as colunas já são VARCHAR e nada muda.
-- =====================================================================

ALTER TABLE caixa ALTER COLUMN status SET DATA TYPE VARCHAR(20);
ALTER TABLE movimentacao_caixa ALTER COLUMN tipo SET DATA TYPE VARCHAR(20);
ALTER TABLE venda ALTER COLUMN status SET DATA TYPE VARCHAR(20);
ALTER TABLE pagamento ALTER COLUMN forma SET DATA TYPE VARCHAR(20);
ALTER TABLE movimentacao_estoque ALTER COLUMN tipo SET DATA TYPE VARCHAR(20);

-- o banco agora recusa qualquer valor fora da lista (ex.: status = 'PAGA'),
-- mesmo que alguém grave direto pelo SQL, sem passar pelo Java
ALTER TABLE caixa ADD CONSTRAINT ck_caixa_status
    CHECK (status IN ('ABERTO', 'FECHADO'));
ALTER TABLE movimentacao_caixa ADD CONSTRAINT ck_movimentacao_caixa_tipo
    CHECK (tipo IN ('SUPRIMENTO', 'SANGRIA'));
ALTER TABLE venda ADD CONSTRAINT ck_venda_status
    CHECK (status IN ('ABERTA', 'FINALIZADA', 'CANCELADA'));
ALTER TABLE pagamento ADD CONSTRAINT ck_pagamento_forma
    CHECK (forma IN ('DINHEIRO', 'CARTAO_DEBITO', 'CARTAO_CREDITO', 'PIX'));
ALTER TABLE movimentacao_estoque ADD CONSTRAINT ck_movimentacao_estoque_tipo
    CHECK (tipo IN ('ENTRADA', 'AJUSTE', 'VENDA', 'ESTORNO_VENDA'));
