---- MODULE SequenceWithAReplacedConstanta ----
EXTENDS Integers
CONSTANT K
Row(x) == <<K, 1>>
Deep(x) == <<<<K, <<K, "s">>>>, <<>>, <<1, <<2>>>>>>
====
