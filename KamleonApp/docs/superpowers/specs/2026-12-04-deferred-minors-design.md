# Menores aplazados de la segunda tanda: diseño corto

## Por qué
Cerrar los cinco menores aplazados antes del merge de `codex/gradle-modernization` a `development`.

## Alcance
No incluye la parte legal, la navegación a periodos pasados en las gráficas ni cambios en el servidor.

## Decisiones
| Menor | Solución | Quién decidió |
|---|---|---|
| Una carga antigua puede vaciar la caché de la sesión nueva | La caché en memoria lleva la marca de su sesión; la de otra sesión no se lee ni puede pisarla | Propuesta, aceptada |
| La marca de reintento usa el reloj del sistema | Todo `MeasuresRepository` usa el reloj inyectado | Propuesta, aceptada |
| La muestra más reciente se relee en cada carga | La consulta pide desde "última + 1 ms", incluido | Propuesta, aceptada |
| El plazo de las medias cuenta desde la hora de la muestra | Ver abajo | Usuario |
| Los pasos opcionales no absorben errores graves | Capturan todo salvo la cancelación y `VirtualMachineError` | Usuario |

## Medias
1. La hora de la muestra es la referencia: 10 minutos desde ella.
2. Si la app recibe una muestra de los últimos 7 días, su día y su mes se vuelven a leer al menos una vez pasados 10 minutos desde que la vio.
3. Cuando llega una muestra nueva, se repasan los últimos 7 días y sus meses: si falta la media, o cuenta menos muestras (`num`) que las del teléfono, se vuelve a pedir, aunque estuviera marcada como inexistente.
4. Durante la espera, cada media se lee una sola vez: una lectura al llegar la muestra y otra en la primera carga pasados los 10 minutos. Una muestra nueva, o el repaso del punto 3, permite leerla al momento. Una lectura que falla se reintenta en la siguiente carga. La anotación vive solo en memoria: tras reiniciar la app hay una lectura de más.

Alternativas descartadas para el punto 4: fiarse de `num` (depende de cómo cuente el servidor), cambiar solo la instalación nueva (deja la relectura con cada muestra) y dejarlo como estaba.

## Enfoques considerados
- **Solo la hora de la muestra más el repaso (3).** Sin datos nuevos guardados; no cubre una subida tardía a la que no siga otra muestra.
- **Solo contar desde que la app la ve (2).** No detecta medias que sigan atrasadas pasado el plazo.
- **Las dos (elegido).** Cuesta una lectura más por periodo afectado y guardar cuándo se vio.

## Riesgos aceptados
- No sabemos si el servidor excluye muestras de `num`. Si lo hace, esos periodos se leen una vez de más con cada muestra nueva, solo dentro de los 7 días.
- Una subida con más de 7 días de retraso queda fuera de 2 y 3.
- Un error grave absorbido en un paso opcional queda como error recuperable, menos visible que un crash.
