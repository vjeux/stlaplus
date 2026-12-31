---- MODULE ArgumentAskedInTheNextState ----
\* After asks for its argument in the next state, and Two gives its own one to it. So for that call, TLC works a and the sum out once more.
EXTENDS Integers, Sequences, TLC
VARIABLES x, y, up
Say(n, v) == IF PrintT(<<n, v>>) THEN v ELSE 0
After(z) == z'
Two(a) == <<a, After(a), a>>
Three(a) == LET b == a + 1 IN <<b, After(b), b>>
Four(a) == LET G(c) == c' IN <<a, G(a), a>>
Init == x = 0 /\ y = 0 /\ up = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 2 * x /\ up' = Two(Say("t", x + y)) \o Three(x) \o Four(x)
Inv == x > 0 => up[1] = up[3] /\ up[4] = x /\ up[5] = x + 1 /\ up[7] = x - 1 /\ up[8] = x
====
