# Blueprint reutilizable de microservicios

Este blueprint convierte patrones observados en `ms-auth` en pautas, no en plantilla de código lista para copiar. Primero lee [MASTER_PROMPT.md](MASTER_PROMPT.md), completa sus parámetros y abre una conversación nueva de Codex desde la raíz del repositorio. Codex debe revisar el código real y las instrucciones aplicables antes de planear. Las capacidades descritas para agentes son roles de trabajo; la ejecución paralela requiere que la interfaz/herramientas de esa sesión la ofrezcan explícitamente.

Lee también `ARCHITECTURE_RULES.md`, `CODING_STANDARDS.md`, `DEPENDENCY_GUIDELINES.md` y `NEW_MICROSERVICE_CHECKLIST.md`. El ejemplo es solo documental. `ms-auth` contiene comportamiento de identidad que no debe copiarse a otros dominios.

Este blueprint no crea una librería compartida y no sustituye decisiones de arquitectura ni requisitos aprobados.

Para flujo reproducible, valida una especificación con `runtime/README.md`, genera el scaffold fuera de `ms-auth`, crea el plan y registra handoffs/estado/informe. Los comandos no invocan ni simulan agentes.

Para seguir el proceso en orden desde la preparación hasta la entrega, consulta el [Manual operativo de desarrollo multiagente](AGENTIC_DEVELOPMENT_MANUAL.md). Incluye comandos del CLI verificados, dependencias reales del plan, prompts por rol y procedimientos de recuperación.
