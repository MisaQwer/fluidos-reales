# Fluidos Reales 2.0 (Fabric, Minecraft Java 26.4.x)

Agua y lava hechas de partículas, con superficie lisa: salpican, se asientan y
chocan con los bloques. **Pruébalo primero en un mundo creativo nuevo.**

## Instalar
Necesitas tres cosas:
- Fabric Loader 0.20.1 o más nuevo para 26.4.1.
- Fabric API 0.170.1+26.4.1 (en la carpeta `mods`).
- `fluidos-reales-2.0.0.jar` (en la carpeta `mods`).

Si ya usaste la versión 1.0, borra `config/fluidosreales.properties` y quita el
.jar viejo.

## Controles
| Acción | Control |
|---|---|
| Verter agua | mantén **G** |
| Verter lava | mantén **H** |
| Borrar todo | **J** |
| Verter con cubeta | clic derecho con cubeta de agua o lava (no se vacía) |
| Usar la cubeta normal | **agáchate** y haz clic derecho |

Las teclas se cambian en Opciones > Controles.

Ojo en supervivencia: para salvarte de una caída con la cubeta tienes que ir
agachado, o poner `cubetasConParticulas=false`.

## Qué hace
- El agua cae, salpica, se nivela en recipientes y la puedes empujar al caminar.
- La lava es espesa, brilla y avanza despacio.
- Donde se tocan agua y lava, desaparecen con vapor.
- Al caer en agua o lava del mundo, las partículas se absorben.

## Límites
- Es solo visual: no se guarda, no quema, no riega, no mueve objetos ni activa
  redstone, y en multijugador solo la ves tú.
- Las gotas sueltas se evaporan y se borra lo que quede a más de 64 bloques.
- Al llegar al máximo de partículas, desaparecen las más viejas.
- La simulación usa el procesador, no la tarjeta gráfica.

## Configuración
`config/fluidosreales.properties` se crea solo. Reinicia el juego al cambiarlo.

| Opción | Normal | Para qué sirve |
|---|---|---|
| `maxParticulas` | 3000 | Entre 500 y 12000. Bájalo a 1500 si hay tirones |
| `cubetasConParticulas` | true | Con `false` las cubetas funcionan como siempre |
| `aguaRealista` | false | Modo por bloques: cambia el agua del mundo |
| `lavaRealista` | false | Lo mismo para la lava |
| `celdasPorTick` | 128 | Solo modo por bloques. Bájalo a 64 si hay tirones |
| `evaporacion` | 0.1 | Solo modo por bloques. 0 = no se secan |

El modo por bloques viene apagado. Si lo enciendes, haz copia de tu mundo:
cambia cómo funcionan las fuentes, cascadas y granjas con agua.

## Compilarlo tú
En GitHub, pestaña **Actions** > "compilar" > artefacto **mod**.
