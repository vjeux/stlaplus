---- MODULE PrintInAnInstancea ----
EXTENDS Integers, Sequences, TLC
CONSTANT K
VARIABLE v
First(a, b) == a + K
Both(a, b) == a + b + a + v
====
