CREATE TABLE articles (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug         VARCHAR(160) NOT NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'draft',
    published_on DATE NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_articles_slug UNIQUE (slug),
    CONSTRAINT ck_articles_status CHECK (status IN ('draft', 'published'))
);

CREATE INDEX idx_articles_status ON articles (status);

CREATE TABLE article_translations (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    article_id  UUID NOT NULL REFERENCES articles (id) ON DELETE CASCADE,
    locale      VARCHAR(5) NOT NULL,
    title       VARCHAR(200) NOT NULL,
    excerpt     VARCHAR(400) NOT NULL,
    body        TEXT NOT NULL,
    CONSTRAINT uq_article_translations_article_locale UNIQUE (article_id, locale)
);
