// UC-004 A1: choosing another topic opens it.
(function () {
    const select = document.getElementById('topic-select');
    if (!select) return;

    select.addEventListener('change', function () {
        if (select.value) window.location.href = select.value;
    });
})();
