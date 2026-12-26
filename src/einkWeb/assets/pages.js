// Run in the displayed document. Only layout numbers go back to Android.
(() => {
    if (location.protocol !== 'https:' || !/(^|\.)reddit\.com$/.test(location.hostname)) return;
    if (window.rrPage || !document.body) return;
    const sheet = document.createElement('style');
    sheet.textContent = `
        html { overflow: hidden !important; height: 100% !important; }
        body {
            position: fixed !important; inset: 0 !important;
            display: block !important; margin: 0 !important; padding: 62px 0 10px !important;
            box-sizing: border-box !important;
            width: 100% !important; height: 100% !important; min-height: 0 !important;
            overflow: hidden !important; scroll-behavior: auto !important;
            column-count: 1 !important; column-gap: 0 !important; column-fill: auto !important;
            overflow-wrap: anywhere;
        }
        body > shreddit-app, main, shreddit-feed, #main-content, #page-container,
        shreddit-comment-tree, shreddit-comments-page, .main-container {
            display: block !important; overflow: visible !important;
            height: auto !important; min-height: 0 !important;
        }
        main { width: 100% !important; max-width: 780px !important; margin-inline: auto !important; }
        shreddit-comment, article, shreddit-post, .link, [slot="comment"], figure { break-inside: avoid-column; }
        h1, h2, h3, .tagline { break-after: avoid-column; }
        img, video, iframe { max-height: 65vh !important; object-fit: contain; }
        p { widows: 2; orphans: 2; }
        [slot="comment"] p, [slot="text-body"] p {
            font-size: 18px !important; line-height: 1.5 !important;
        }
        * { animation: none !important; transition: none !important; scroll-behavior: auto !important; }
    `;
    let page = 0;
    let path;
    window.rrPage = (step, enabled, resume) => {
        const root = document.body;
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
