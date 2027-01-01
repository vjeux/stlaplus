---- MODULE PlainTruthsBeforeAColon ----
\* As in PlainDataBeforeAColon, but there is no string and no name in the data: TLC looks for the signs >>, << and : because of TRUE and FALSE alone.
VARIABLE x
A == <<TRUE, FALSE, {1, 2}>>
B == "zz"
Init == x = {"zz", ":", "yy"}
Next == x' = {A}
Inv == x = {}
====
