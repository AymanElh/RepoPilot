# RepoPilot v0.2.0 release proposal

The next release should let a developer trace a feature across a TypeScript frontend and a Java backend. A good first example is RepoPilot itself. Ask “What happens when I click **Index repository**?” and follow the answer from the Angular submit handler to the Spring endpoint, with a GitHub link to each part.

## Starting point

RepoPilot already indexes a GitHub commit, offers semantic code search, and answers questions with Gemini or Ollama using retrieved source. The current `fixes` branch also includes a responsive workspace, a chat submission fix, a search score mapping fix, and a backend refactor that centralizes repository state changes. Build on those changes. The main gap is that file discovery and chunking accept only Java, so the frontend half of the example never reaches search or chat.

## Features proposed for this release

| Feature | What the developer will see |
| --- | --- |
| Java and TypeScript indexing | Submit a Java-only, TypeScript-only, or mixed repository through the existing form. Index authored `.java` and `.ts` files, including tests. Skip `.d.ts` declarations and dependency or build directories such as `node_modules`, `dist`, `.angular`, `target`, and `build`. |
| Cross-language code search | Search once across both languages in the selected repository. Each match shows a snippet and opens the matching lines at the indexed commit. |
| Cross-language chat | Ask how a frontend action reaches the backend. When the retrieved evidence covers both sides, the answer can cite both the TypeScript caller and the Java handler. |
| Index coverage in the library | See Java and TypeScript file counts alongside the chunk count. A repository with no indexable source gets an error that names the supported file types. |
| Upgrade an existing index | Resubmit a previously indexed repository to include TypeScript even if its commit has not changed. Subsequent submissions at the same commit reuse the upgraded index. |

## Implementation order

1. **Start with a mixed-repository fixture.** Include one Java handler, one TypeScript caller, a declaration file, and a generated TypeScript file under `dist/`. Extend `RepositorySourceExtractor` so discovery selects exactly the two authored source files. Use the same supported-file rules in discovery and chunking.
2. **Generalize the line-based chunker.** Adapt `JavaCodeChunker` to accept both languages. Keep the existing 100-line windows and 20-line overlap. Verify that every chunk carries a repository-relative path and inclusive, one-based line numbers, including the final partial window. Exercise this through `RepositoryIngestionService`.
3. **Make existing indexes upgradeable.** Add a Flyway migration for TypeScript file counts and an index format version. Treat existing rows as the Java-only format. In `RepositoryService.startIndexing`, reuse a ready index only when both the commit and format match. Record the new version and counts after a successful run. Verify that retrying an interrupted upgrade produces one complete set of searchable chunks.
4. **Expose coverage through the API and Angular.** Keep the existing `javaFiles` response field and add `typeScriptFiles`. Update the Angular API model, library counts, and indexing messages. Update the README with supported files and the one-time resubmission step.
5. **Verify retrieval through the public search and chat endpoints.** Check that both can retrieve TypeScript and Java chunks from the same indexed commit. Open the returned GitHub links and compare their highlighted lines with the snippets. Use a second indexed repository to verify that results stay scoped to the selected one.

## Release criteria

- [ ] Java-only, TypeScript-only, and mixed fixtures reach **Ready** with the expected counts. A fixture containing only excluded files reports why indexing failed.
- [ ] A Java-only index created by the previous release upgrades at the same commit. A second submission skips indexing, and a failed upgrade can be retried without duplicate results.
- [ ] The backend tests pass with `./mvnw test` from `backend/`. The frontend tests and production build pass with `npm test -- --watch=false` and `npm run build` from `frontend/`.
- [ ] In a running instance, index RepoPilot, find its Angular submit handler through search, and ask the opening question in chat. Confirm that the cited Angular and Spring lines explain the request end to end.
