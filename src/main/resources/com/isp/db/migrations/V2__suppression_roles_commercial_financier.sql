-- Les rôles AGENT_COMMERCIAL et FINANCIER n'existent plus : leurs comptes sont supprimés.
-- Le journal, les alertes et les tickets qui les référencent passent à NULL (ON DELETE SET NULL).

DELETE FROM utilisateurs WHERE role IN ('AGENT_COMMERCIAL', 'FINANCIER');
