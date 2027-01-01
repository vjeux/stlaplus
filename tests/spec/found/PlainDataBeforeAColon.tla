---- MODULE PlainDataBeforeAColon ----
\* TLC orders strings by which one it has seen first. When it comes to a name such as TRUE, it looks for the signs >>, << and :, so here ":" comes before "zz", although it only stands behind it.
\* Nothing may be extended: other modules have names in them, and those would come first.
VARIABLE x
A == <<TRUE, FALSE, [k |-> 1]>>
B == "zz"
Init == x = {"zz", ":", "yy"}
Next == x' = {A}
Inv == x = {}
====
