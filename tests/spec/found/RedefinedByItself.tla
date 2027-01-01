---- MODULE RedefinedByItself ----
\* tlc: -Dtlc2.tool.impl.SpecProcessor.allowCyclicRedefinitions=true
\* The configuration puts a definition in place of another one that it uses itself. With this option TLC does that: it changes the operator everywhere but in the new definition. What was known about the definitions that use it doesn't hold any more: Use asks for its argument in the next state now.
EXTENDS Naturals
VARIABLE x
Old(a) == a
New(a) == Old(a) + a'
Use(b) == Old(b)
Init == x = 0
Next == /\ x < 5
        /\ x' = x + 1
        /\ Use(x) = 2 * x + 1
====
