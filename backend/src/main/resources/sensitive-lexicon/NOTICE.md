# Bundled sensitive lexicon notice

The files under `vocabulary/` are copied from:

- Project: `konsheng/Sensitive-lexicon`
- Source: https://github.com/konsheng/Sensitive-lexicon/tree/main/Vocabulary
- Upstream revision: `d967c30b053fa40b06c5a0dddf0be493f2dfae46`
- License: MIT; the upstream license text is retained in `LICENSE`.

Integration policy:

- Blank lines and comments are ignored. Category-specific libraries require at least two characters; broad aggregate libraries require at least three characters to reduce false positives from common words.
- Matching is case-insensitive after Unicode NFKC normalization.
- Matched terms are never returned to end users or written into audit summaries; only categories are recorded.
- Database-managed privacy, credential, and custom rules remain active alongside this bundled lexicon.
