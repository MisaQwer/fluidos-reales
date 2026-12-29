# Fluidos Reales (Fabric, Minecraft Java 26.4.x)

**Haz una copia de tu mundo antes, o pruébalo en un mundo nuevo creativo.**

## 1. Compilar el .jar (gratis, en GitHub)
1. Crea un repositorio nuevo en github.com.
2. Sube TODO el contenido de esta carpeta (Add file > Upload files).
3. Comprueba que exista `.github/workflows/compilar.yml`. Si no subió, créalo con
   Add file > Create new file, escribe esa ruta como nombre y pega su contenido.
4. Pestaña **Actions** > ejecución "compilar" > descarga el artefacto **mod**.
5. Dentro está `fluidos-reales-1.0.0.jar`.

Si la compilación sale en rojo, copia el error y pásamelo.

## 2. Instalar
- Instala Fabric Loader 0.20.1 o más nuevo para 26.4.1.
- Pon el .jar en la carpeta `mods`. No necesita Fabric API.

## 3. Shader (aspecto)
- Instala Sodium e Iris para 26.4.
- Pon el zip del shader en `shaderpacks` sin descomprimir y actívalo en Video > Shaders.
- Si se ve mal, cambia Graphics API a "Prefer OpenGL".

## Qué hace
- El agua que viertes tiene volumen limitado: cae, busca los bordes y se nivela.
- La lava es espesa: avanza poco a poco y forma montículos.
- Mares, ríos y lagos (fuentes juntas) no se gastan.
- Los charcos finísimos pueden secarse.

## Cambios importantes frente a vanilla
- Las fuentes infinitas de cubeta ya no funcionan igual.
- Los manantiales y cascadas de una sola fuente se vacían cuando se actualizan.
- Si abres un lago hacia una cueva o barranco, se inunda hasta que tapes la fuga.
- El agua ya no arrastra antorchas ni redstone, y las granjas que dependan de eso fallarán.
- No simula presión hacia arriba (vasos comunicantes).

## Configuración
`config/fluidosreales.properties` (se crea solo). Con `aguaRealista=false` vuelve el agua normal.
Si hay tirones, baja `celdasPorTick` a 64.
