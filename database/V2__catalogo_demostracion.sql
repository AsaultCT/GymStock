INSERT INTO categoria(nombre) VALUES ('Proteínas'),('Creatinas'),('Hidratación');
INSERT INTO producto(categoria_id,nombre,marca,descripcion,presentacion,ficha,precauciones,precio,stock,minimo,imagen,activo) VALUES
(1,'Whey Cacao','Serie Base','Proteína de suero con cacao, en envase de tapa roscada.','900 g · Cacao','Polvo de suero de leche y cacao.','Contiene leche. Revisar la etiqueta antes de consumir.',148000,18,4,'cacao',true),
(2,'Creatina Mono','Serie Base','Monohidrato de creatina sin sabor, en polvo.','300 g · Neutra','Ingrediente único: monohidrato de creatina.','Consultar con un profesional en caso de embarazo o enfermedad renal.',89000,14,3,'mono',true),
(3,'Sales Cítricas','Cota Norte','Mezcla soluble de sales con sabor a limón.','240 g · Limón','Mezcla en polvo con sodio y potasio.','Revisar el contenido de sodio si se sigue una dieta restringida.',54000,3,4,'sales',true),
(1,'Vegetal Vainilla','Cota Norte','Mezcla de proteínas vegetales en presentación de recarga.','750 g · Vainilla','Proteína de arveja y arroz.','Puede contener trazas de leche.',126000,8,2,'vegetal',true);
INSERT INTO movimiento(producto_id,tipo,cantidad,motivo,fecha) SELECT id,'ENTRADA',stock,'Apertura · inventario de demostración',CURRENT_TIMESTAMP FROM producto;
INSERT INTO promocion(producto_id,porcentaje,inicio,fin,activo) VALUES(1,10,'2025-01-01','2030-12-31',true);
