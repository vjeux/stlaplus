---- MODULE InstanceWithEnabled1a ----
EXTENDS Integers, TLC
CONSTANTS k, l
Only(a) == a + 10 * k + 100 * l
Next2(a, b) == Only(a) + 1000 * Only(b)
Third(a) == LET c == a + k IN Next2(c, l) + Next2(a, c)
Later(f, a) == f[a] + f[a + 1] + Only(a)
====
