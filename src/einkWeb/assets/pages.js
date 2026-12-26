// Run in the displayed document. Only layout numbers go back to Android.
(() => {
    if (location.protocol !== 'https:' || !/(^|\.)reddit\.com$/.test(location.hostname)) return;
    if (window.rrPage || !document.body) return;
    // Match only install links in a promotion. Other dialogs keep their own behavior.
    const installLink = 'a[slot="primary-button"]:is(' +
        '[href^="https://reddit.onelink.me/"], [href^="https://applink.reddit.com/"])';
    const promotionStyle = document.createElement('style');
    promotionStyle.textContent = `
        .configured-xpromo:has(${installLink}) { display: none !important; }
        body.rpl-scroll-lock:where(:has(.configured-xpromo ${installLink}):not(:has(dialog[open], [aria-modal="true"]))) {
            overflow: visible !important;
        }`;

    const sheet = document.createElement('style');
    sheet.textContent = `
        html { overflow: hidden !important; height: 100% !important; }
        body, html body.rpl-scroll-lock {
            position: fixed !important; inset: 0 !important; box-sizing: border-box !important;
            display: block !important; margin: 0 !important; padding: 12px 0 !important;
            width: 100% !important; height: 100% !important; min-height: 0 !important;
            overflow: hidden !important; scroll-behavior: auto !important;
            column-count: 1 !important; column-gap: 0 !important; column-fill: auto !important;
            overflow-wrap: anywhere;
            --ink-body: 19px; --ink-title: 21px; --ink-preview: 16px;
        }
        @media (min-width: 720px) {
            body, html body.rpl-scroll-lock { --ink-body: 21px; --ink-title: 24px; --ink-preview: 18px; }
        }

        /* The native toolbar and the reading column replace the site's navigation rails. */
        shreddit-app:has(shreddit-feed, shreddit-post) :is(reddit-header-small, reddit-header-large),
        .subreddit-feed-masthead, community-highlight-carousel, #right-sidebar-container, #left-sidebar-container,
        #mosaic-pdp-feed, main > [id$="_related"] { display: none !important; }
        body > shreddit-app, shreddit-app > .grid-container, #subgrid-container,
        .main-container, main, #page-container, shreddit-feed, shreddit-comment-tree,
        shreddit-comment-tree > section, shreddit-comments-page {
            display: block !important; overflow: visible !important;
            height: auto !important; min-height: 0 !important;
            padding: 0 !important; margin: 0 auto !important;
            width: 100% !important; background: white !important; color: #111 !important;
        }
        main { max-width: 850px !important; }
        @media (min-width: 600px) {
            main { width: calc(100% - 56px) !important; }
        }
        p { widows: 2; orphans: 2; }
        h1, h2, h3, .tagline, summary { break-after: avoid-column; }
        img, video, iframe { max-height: 55vh !important; object-fit: contain; }
        figure, .link, shreddit-feed article, shreddit-ad-post { break-inside: avoid-column; }
        * { animation: none !important; transition: none !important; scroll-behavior: auto !important; }

        /* Keep live links, metadata, reply expansion and the site's own comment tree. */
        shreddit-post [slot="title"] {
            font: bold var(--ink-title)/1.18 serif !important; color: #111 !important;
        }
        main > shreddit-post [slot="title"] { font-size: 26px !important; }
        [slot="comment"] p, [slot="text-body"] p {
            font: var(--ink-body)/1.38 serif !important; color: #111 !important;
            margin-block: 0 .36em !important;
        }
        [slot="comment"] blockquote {
            margin: 0 0 .45em !important; border-inline-start: 3px solid #666 !important;
            padding: 0 0 0 .7em !important;
        }
        [slot="comment"] blockquote p { margin: 0 !important; }
        [slot="comment"] { overflow: visible !important; }
        shreddit-comment:not([hidden]):not([aria-hidden="true"]) {
            display: block; padding-block: 5px !important;
        }
        shreddit-comment[depth="0"], shreddit-feed article { border-top: 1px solid #888 !important; }
        shreddit-comment-tree > section {
            box-sizing: border-box !important; padding-inline: 16px !important;
        }
        shreddit-comment > details > summary { break-inside: avoid-column; }
        shreddit-comment > details > .comment-main-grid,
        shreddit-comment > details > .comment-main-grid > div:first-child {
            break-before: avoid-column;
        }
        shreddit-comment [slot="actionRow"]:has(shreddit-comment-action-row) { min-height: 0 !important; }
        shreddit-comment shreddit-comment-action-row,
        shreddit-feed > hr { display: none !important; }
        [slot="credit-bar"], [slot="post-flair"], [slot="commentMeta"], summary img {
            filter: grayscale(1);
        }
        [slot="commentMeta"] a { color: #111 !important; font-size: 14px !important; }

        /* Compact listings only. The opened post keeps its full text and media. */
        shreddit-feed article shreddit-post {
            position: relative !important; padding: 5px 16px !important; margin-inline: 0 !important;
            box-sizing: border-box !important; border-radius: 0 !important;
        }
        shreddit-feed .feed-card-text-preview {
            -webkit-line-clamp: 2 !important; padding-block: 0 !important;
            font: var(--ink-preview)/1.32 serif !important;
        }
        shreddit-feed .feed-card-text-preview p { font: inherit !important; margin: 0 !important; }
        shreddit-feed article shreddit-post:has([slot="post-media-container"]) [slot="title"] {
            padding-inline-end: 86px !important; min-height: 72px !important;
        }
        shreddit-feed article shreddit-post [slot="post-media-container"] {
            position: absolute !important; inset-inline-end: 16px !important; top: 43px !important;
            width: 72px !important; height: 72px !important; overflow: hidden !important;
            pointer-events: none !important; border-radius: 3px !important; filter: grayscale(1);
        }
        shreddit-feed article shreddit-post [slot="post-media-container"] :is(
            div.relative, img, video, shreddit-player, gallery-carousel, ul
        ) {
            width: 72px !important; height: 72px !important; min-height: 0 !important;
            max-height: 72px !important; object-fit: cover !important;
        }
        shreddit-ad-post [slot="post-media-container"] > div.relative:has(img, video, shreddit-player) {
            height: 150px !important; min-height: 0 !important; aspect-ratio: auto !important;
        }
        shreddit-ad-post [slot="post-media-container"] img { object-fit: contain !important; filter: grayscale(1); }
    `;
    let page = 0;
    let path;
    window.rrPage = (step, enabled, resume) => {
        const root = document.body;
        if (!promotionStyle.isConnected) document.head.appendChild(promotionStyle);
        if (!enabled) {
            root.scrollLeft = 0;
            sheet.remove();
            return [0, 0];
        }
        if (!sheet.isConnected) document.head.appendChild(sheet);
        if (path !== location.pathname) {
            path = location.pathname;
            page = 0;
        }
        const width = root.clientWidth;
        if (!width || !sheet.sheet || getComputedStyle(root).columnCount !== '1') {
            sheet.remove();
            return [0, 0];
        }
        const count = Math.max(1, Math.round(root.scrollWidth / width));
        page = Math.max(0, Math.min(count - 1, (resume == null ? page : resume) + step));
        root.scrollLeft = page * width;
        // A sidebar or floating panel can extend vertically past the columns on tablets.
        const stalled = count === 1 && root.scrollHeight > root.clientHeight + 1;
        if (stalled || Math.abs(root.scrollLeft - page * width) > 1) {
            sheet.remove();
            return [0, 0];
        }
        return [page + 1, count];
    };
})();
