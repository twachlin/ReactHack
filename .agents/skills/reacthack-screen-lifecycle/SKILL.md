---
name: reacthack-screen-lifecycle
description: Resuelve reanudación, restauración, efectos únicos y carreras de sesión en ReactHack ante recreación de Activity, cambios de configuración o callbacks tardíos.
---

# Ciclo de vida y concurrencia

- Al entrar directamente reconstruí la pantalla con argumentos mínimos. Al volver de Ajustes consultá la disponibilidad real de accesibilidad. Lanzá el consentimiento desde una acción explícita y consumí el resultado una sola vez.
- El servicio posee la sesión. Recrear la Activity o cambiar a la app autorizada no debe duplicar el lector ni interrumpir una captura válida.
- Usá SavedStateHandle para claves o borradores pequeños. Tras muerte del proceso partí de un estado inactivo. Separá avisos puntuales de condiciones persistentes como la pérdida de permisos.

## Carreras que hay que probar

1. Iniciar → detener durante el consentimiento → recibir aprobación tardía. Descartá el resultado invalidado.
2. Sesión A → parar → sesión B → callback de A. Asociá trabajos y resultados a la sesión de origen. Liberá recursos propios de A sin afectar B.
3. Calibración A → B → A con detección pendiente. Usá una revisión o cancelación equivalente para impedir que un resultado viejo pase por vigente.
4. Parada por notificación y revocación simultáneas. Cerrá primero la entrada de gestos y hacé idempotente la liberación. Una finalización tardía de un gesto enviado no puede reactivar el controlador.

Usá resultados diferidos en pruebas. Verificá estado final, cantidad de inicios, cierres y avisos, y ausencia de envíos posteriores a la parada.
