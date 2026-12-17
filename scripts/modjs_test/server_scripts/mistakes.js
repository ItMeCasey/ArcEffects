// Every mistake here has to be logged with this file and its line, and none may stop the lines after it.
ArcEffects.define('test:bad', { preset: 'nope' });
ArcEffects.play('laser').color('purple');
ArcEffects.define('test:after_mistakes', { preset: 'laser' });
console.log('mistakes.js reached its last line: ' + ArcEffects.exists('test:after_mistakes'));
