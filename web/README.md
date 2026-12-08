# Web contract consumer

This is intentionally tiny. Its job is to fail when the backend contract breaks.

```bash
pnpm install
pnpm contract:gen
pnpm typecheck
pnpm mock        # http://127.0.0.1:4010
```

- `src/api/*.generated.ts` is generated from `contracts/openapi/*.yaml`; do not edit it.
- `src/contract-smoke.ts` is the consumer typecheck. Renaming `terminalCode`, changing its
  nullability, or removing a required field makes `pnpm typecheck` fail.
- `mock-server.mjs` serves the same example files as the backend contract tests.
  It is zero-dependency and deliberately readable; Prism can replace it later without
  changing the contract or the examples.
