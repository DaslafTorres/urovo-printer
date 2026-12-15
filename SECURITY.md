# Política de seguridad

## Versiones soportadas

| Versión | Soporte |
| --- | --- |
| 1.0.x | Sí |

## Cómo reportar una vulnerabilidad

No abras un issue público para problemas de seguridad. Usa
**Security → Report a vulnerability** en GitHub (Security Advisories) o contacta
al mantenedor del repositorio por privado.

Incluye:

- versión de la app y del SDK de Urovo;
- modelo de equipo y versión de Android;
- pasos para reproducir;
- impacto estimado.

## Alcance

Este proyecto procesa documentos tributarios localmente. Son especialmente
relevantes:

- exposición de PDF o datos de boletas;
- escritura fuera de las carpetas propias;
- permisos excesivos;
- ejecución de código a través de PDFs manipulados.

## Buenas prácticas para usuarios

- Descarga la app solo desde las releases de este repositorio.
- No instales APKs de origen desconocido.
- Borra periódicamente los PDF de `Descargas` / `Documentos`.
- Mantén el equipo con bloqueo de pantalla y trata las boletas como información
  confidencial.
