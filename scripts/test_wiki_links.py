import unittest
from prepare_wiki import wiki_links


class WikiLinksTest(unittest.TestCase):
    def test_only_local_page_links_are_converted(self):
        text = "[Install](Installation.md#manual-installation) [Other](Other.md) [External](https://example.org/Installation.md)"
        expected = "[Install](Installation#manual-installation) [Other](Other.md) [External](https://example.org/Installation.md)"
        self.assertEqual(wiki_links(text, {"Installation"}), expected)
