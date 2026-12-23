(*
    Writes the typed parse tree as text, for the translator to Blood.

    This file is an addition to Poly/ML and is distributed under the same license:

    This library is free software; you can redistribute it and/or
    modify it under the terms of the GNU Lesser General Public
    License version 2.1 as published by the Free Software Foundation.

    This library is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
    Lesser General Public License for more details.
*)

(*
    The output is a sequence of trees: ( tag child ... ), numbers and "strings".
    Files, types and values that occur often are numbered: (=t 12 tree) defines a type, t12 refers to it.
*)
signature DUMPSIG =
sig
    type parsetree
    type types
    type values
    type typeConstrSet
    type location =
        { file: string, startLine: FixedInt.int, startPosition: FixedInt.int,
          endLine: FixedInt.int, endPosition: FixedInt.int }

    (* Whether anything is to be written. *)
    val enabled: unit -> bool
    val out: string -> unit
    val str: string -> unit
    val loc: location -> unit
    val ty: types -> unit
    val value: values -> unit
    val typeSet: typeConstrSet -> unit
    val tree: parsetree -> unit
    val flush: unit -> unit
end;
