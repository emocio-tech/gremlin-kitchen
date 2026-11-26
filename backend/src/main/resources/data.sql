-- Starter pantry (feature 003). Reset at each startup: the table is emptied then reloaded with the
-- starter set, so edits made through the API do not survive a restart (feature 007, FR-018).
DELETE FROM pantry_ingredient;
MERGE INTO pantry_ingredient AS target
USING (VALUES
        ('Farine de blé', 'farine de ble', 1, 'KG'),
        ('Pâtes', 'pates', 500, 'G'),
        ('Riz', 'riz', 1, 'KG'),
        ('Pommes de terre', 'pommes de terre', 1.5, 'KG'),
        ('Semoule', 'semoule', 500, 'G'),
        ('Lentilles vertes', 'lentilles vertes', 500, 'G'),
        ('Flocons d’avoine', 'flocons d’avoine', 500, 'G'),
        ('Œufs', 'oeufs', 12, 'UNIT'),
        ('Lait', 'lait', 1, 'L'),
        ('Beurre', 'beurre', 250, 'G'),
        ('Crème fraîche', 'creme fraiche', 200, 'ML'),
        ('Fromage râpé', 'fromage rape', 200, 'G'),
        ('Yaourt nature', 'yaourt nature', 4, 'UNIT'),
        ('Tomates', 'tomates', 6, 'UNIT'),
        ('Oignons', 'oignons', 4, 'UNIT'),
        ('Gousses d’ail', 'gousses d’ail', 10, 'UNIT'),
        ('Carottes', 'carottes', 500, 'G'),
        ('Courgettes', 'courgettes', 3, 'UNIT'),
        ('Poivrons', 'poivrons', 2, 'UNIT'),
        ('Champignons de Paris', 'champignons de paris', 250, 'G'),
        ('Épinards', 'epinards', 300, 'G'),
        ('Tomates concassées', 'tomates concassees', 800, 'G'),
        ('Pommes', 'pommes', 4, 'UNIT'),
        ('Citrons', 'citrons', 2, 'UNIT'),
        ('Bananes', 'bananes', 3, 'UNIT'),
        ('Sel', 'sel', 500, 'G'),
        ('Poivre noir', 'poivre noir', 50, 'G'),
        ('Paprika', 'paprika', 40, 'G'),
        ('Cumin', 'cumin', 30, 'G'),
        ('Herbes de Provence', 'herbes de provence', 20, 'G'),
        ('Cannelle', 'cannelle', 30, 'G'),
        ('Moutarde de Dijon', 'moutarde de dijon', 200, 'G'),
        ('Vinaigre balsamique', 'vinaigre balsamique', 250, 'ML'),
        ('Huile d’olive', 'huile d’olive', 750, 'ML'),
        ('Huile de tournesol', 'huile de tournesol', 1, 'L'),
        ('Sucre', 'sucre', 1, 'KG'),
        ('Chocolat noir', 'chocolat noir', 200, 'G'),
        ('Levure chimique', 'levure chimique', 5, 'UNIT'),
        ('Miel', 'miel', 250, 'G'),
        ('Sucre vanillé', 'sucre vanille', 6, 'UNIT')
) AS source (name, normalized_name, quantity, unit)
ON target.name = source.name
WHEN NOT MATCHED THEN
    INSERT (name, normalized_name, quantity, unit)
    VALUES (source.name, source.normalized_name, source.quantity, source.unit);
