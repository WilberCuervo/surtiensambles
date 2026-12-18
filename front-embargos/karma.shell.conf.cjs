const path = require('path');

module.exports = (config) => {
  config.set({
    basePath: '',
    frameworks: ['jasmine', '@angular-devkit/build-angular'],
    plugins: [
      require('karma-jasmine'),
      require('karma-chrome-launcher'),
      require('@angular-devkit/build-angular/plugins/karma')
    ],
    client: { clearContext: false },
    browsers: ['ChromeHeadlessShell'],
    customLaunchers: {
      ChromeHeadlessShell: {
        base: 'ChromeHeadless',
        flags: [
          '--disable-gpu',
          '--disable-gpu-compositing',
          '--disable-gpu-sandbox',
          '--in-process-gpu',
          '--use-angle=swiftshader',
          '--use-gl=angle',
          '--disable-features=Vulkan',
          '--disable-gpu-shader-disk-cache',
          '--disable-gpu-program-cache',
          '--disable-dev-shm-usage',
          '--remote-debugging-port=0',
          `--user-data-dir=${path.resolve(__dirname, '.angular', 'karma-shell-chrome')}`
        ]
      }
    }
  });
};
