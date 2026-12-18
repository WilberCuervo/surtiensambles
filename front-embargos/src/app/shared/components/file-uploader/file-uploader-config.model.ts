export interface FileUploaderConfig {
  title?: string;                 // título en la card
  accept?: string;                // ejemplo: "application/pdf" o ".pdf,.png"
  allowedExtensions?: string[];   // ejemplo: ["pdf"]
  maxFileSizeMB?: number;         // ejemplo: 20
  multiple?: boolean;             // true/false
  required?: boolean;             // si exige al menos 1
  hint?: string;                  // texto guía
  buttonText?: string;            // "Seleccionar archivos"
  disabled?: boolean;
}

