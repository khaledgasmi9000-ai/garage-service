// Prints an access token for the API page, valid for 5 minutes: node infra/token.mjs leila
import { signIn } from './lib.mjs';

console.log(await signIn(process.argv[2] ?? 'leila'));
