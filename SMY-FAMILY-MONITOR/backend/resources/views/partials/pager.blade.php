@if ($items->hasPages())
    <nav class="pager" aria-label="Sahifalar">
        <span>@if ($items->previousPageUrl())<a href="{{ $items->previousPageUrl() }}">← Yangiroq</a>@endif</span>
        <span>@if ($items->nextPageUrl())<a href="{{ $items->nextPageUrl() }}">Eskiroq →</a>@endif</span>
    </nav>
@endif
