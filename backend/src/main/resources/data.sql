-- Starter pantry (feature 003). Reset at each startup: the table is emptied then reloaded with the
-- starter set, so edits made through the API do not survive a restart (feature 007, FR-018).
DELETE FROM pantry_ingredient;
MERGE INTO pantry_ingredient AS target
USING (VALUES
        ('Farine de blé', 1, 'KG'),
        ('Pâtes', 500, 'G'),
        ('Riz', 1, 'KG'),
        ('Pommes de terre', 1.5, 'KG'),
        ('Semoule', 500, 'G'),
        ('Lentilles vertes', 500, 'G'),
        ('Flocons d’avoine', 500, 'G'),
        ('Œufs', 12, 'UNIT'),
        ('Lait', 1, 'L'),
        ('Beurre', 250, 'G'),
        ('Crème fraîche', 200, 'ML'),
        ('Fromage râpé', 200, 'G'),
        ('Yaourt nature', 4, 'UNIT'),
        ('Tomates', 6, 'UNIT'),
        ('Oignons', 4, 'UNIT'),
        ('Gousses d’ail', 10, 'UNIT'),
        ('Carottes', 500, 'G'),
        ('Courgettes', 3, 'UNIT'),
        ('Poivrons', 2, 'UNIT'),
        ('Champignons de Paris', 250, 'G'),
        ('Épinards', 300, 'G'),
        ('Tomates concassées', 800, 'G'),
        ('Pommes', 4, 'UNIT'),
        ('Citrons', 2, 'UNIT'),
        ('Bananes', 3, 'UNIT'),
        ('Sel', 500, 'G'),
        ('Poivre noir', 50, 'G'),
        ('Paprika', 40, 'G'),
        ('Cumin', 30, 'G'),
        ('Herbes de Provence', 20, 'G'),
        ('Cannelle', 30, 'G'),
        ('Moutarde de Dijon', 200, 'G'),
        ('Vinaigre balsamique', 250, 'ML'),
        ('Huile d’olive', 750, 'ML'),
        ('Huile de tournesol', 1, 'L'),
        ('Sucre', 1, 'KG'),
        ('Chocolat noir', 200, 'G'),
        ('Levure chimique', 5, 'UNIT'),
        ('Miel', 250, 'G'),
        ('Sucre vanillé', 6, 'UNIT')
) AS source (name, quantity, unit)
ON target.name = source.name
WHEN NOT MATCHED THEN
    INSERT (name, quantity, unit) VALUES (source.name, source.quantity, source.unit);
