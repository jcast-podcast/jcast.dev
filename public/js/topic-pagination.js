// UC-004 Step 5-7: three items per page (BR-002), episodes and articles counted together; a group without an item
// on the page is hidden.
(function () {
    const nav = document.getElementById('content-pagination');
    if (!nav) return;

    const pageSize = 3;
    const sections = [
        { section: document.getElementById('episodes-section'), grid: document.getElementById('episodes-grid') },
        { section: document.getElementById('posts-section'), grid: document.getElementById('posts-grid') }
    ].filter(function (s) { return s.section && s.grid; });

    sections.forEach(function (s) {
        s.cards = Array.prototype.slice.call(s.grid.children);
    });

    const flatCards = [];
    sections.forEach(function (s) {
        s.cards.forEach(function (card) {
            flatCards.push(card);
        });
    });

    const totalPages = Math.max(1, Math.ceil(flatCards.length / pageSize));
    let current = 0;
    const prevBtn = nav.querySelector('[data-action="prev"]');
    const nextBtn = nav.querySelector('[data-action="next"]');
    const currentEl = nav.querySelector('[data-current]');

    function render() {
        flatCards.forEach(function (card, i) {
            card.style.display = Math.floor(i / pageSize) === current ? '' : 'none';
        });
        sections.forEach(function (s) {
            const anyVisible = s.cards.some(function (card) {
                return card.style.display !== 'none';
            });
            s.section.style.display = anyVisible ? '' : 'none';
        });
        currentEl.textContent = String(current + 1);
        prevBtn.classList.toggle('pagination-btn--disabled', current === 0);
        nextBtn.classList.toggle('pagination-btn--disabled', current === totalPages - 1);
    }

    prevBtn.addEventListener('click', function () {
        if (current === 0) return;
        current -= 1;
        render();
        nav.scrollIntoView({ behavior: 'smooth', block: 'center' });
    });
    nextBtn.addEventListener('click', function () {
        if (current === totalPages - 1) return;
        current += 1;
        render();
        nav.scrollIntoView({ behavior: 'smooth', block: 'center' });
    });

    render();
})();
