# Generación del scaffold

`generate` produce un starter genérico aislado en un destino inexistente. Antes de ejecutarlo consulta `python ms-auth/blueprint/runtime/cli.py generate --help`. Ejemplo:

```powershell
python ms-auth/blueprint/runtime/cli.py generate `
  --spec ms-auth/blueprint/runtime/spec/examples/location-catalog.json `
  --destination generated-services/location-catalog-demo
```

Dentro del repositorio solo permite rutas bajo `generated-services/`; rechaza el repo raíz, `ms-auth`, `blueprint` y cualquier destino ya existente. No sobrescribe ni elimina. Si ocurre un error después de crear el directorio, el scaffold parcial se conserva para inspección.

La salida se renderiza desde `templates/generic/`; crea Maven/Java 21, la clase de arranque, marcadores `domain/application/infrastructure`, `application.yaml`, pruebas y documentación mínima. No clona ni copia archivos de `ms-auth`, variables secretas, `.env`, claves privadas, datos, logs, cachés o `target/`. Tampoco agrega controladores, persistencia ni autenticación. La especificación se copia a `.codex-workflow/specification.json`; sus funcionalidades son requisitos para trabajo futuro, no implementación autogenerada.

Las pruebas verifican que el scaffold contiene sus archivos esperados y excluye nombres de secretos, autenticación accidental y artefactos de compilación/caché. `validate-run` detecta archivos sensibles y symlinks, pero permite `target/` si un build posterior lo crea. Los templates genéricos permanecen separados de la implementación específica de `ms-auth`.
