export const environment = {
  production: true,
  idleTimeoutMs: 60000, //300000

  // en el navegador, el gateway lo verás como localhost:8080
  gatewayBaseUrl: 'http://localhost:8080',
  authApiPath: '/api/auth',

  flowDocumentsEndpoint: "/flowdocuments",

  validationEmbargosEndpoint: "/verificacion",
  
  processEmbargosEndpoint: "/process",

  catalogosEmbargosEndPoint: "/catalogos",
  catalogosTipoProcesoEndpoint: "/catalogosTipoProceso/tipo-proceso",
};
