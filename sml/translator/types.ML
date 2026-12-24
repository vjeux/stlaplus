(*  Title:      types.ML

The types of values that are printed: a table that sml/runtime/pretty.blood reads.
*)

structure Types =
struct

open Core;
local open Dump in

val numbers = Unsynchronized.ref (Symtab.empty: int Symtab.table);
val entries = Unsynchronized.ref (Inttab.empty: string Inttab.table);

val prim_cons =
 [("option", (["'0"], [("NONE", Elab.none_con, TRec []), ("SOME", Elab.some_con, TVar (0, false))])),
  ("list", (["'0"], []))];

fun number ty =
  let val key = full_ty ty in
    (case Symtab.lookup (! numbers) key of
      SOME n => n
    | NONE =>
        let
          val n = Symtab.size (! numbers);
          val _ = Unsynchronized.change numbers (Symtab.update (key, n));
          val _ = Unsynchronized.change entries (Inttab.update (n, space_implode " " (describe ty)));
        in n end)
  end

and text ty = string_of_int (number ty)

and describe ty =
  (case ty of
    TVar _ => ["?"]
  | TFun _ => ["F"]
  | TBad => ["E"]
  | TOver l => (case Dump.default_type l of "IntInf.int" => describe (TCon ("int", "IntInf.int", [])) | d => describe (TCon (d, d, [])))
  | TRec [] => ["U"]
  | TRec fs =>
      let val fs' = sort (label_ord o apply2 #1) fs in
        if length fs >= 2 andalso map #1 fs' = map string_of_int (1 upto length fs) then "T" :: map (text o #2) fs'
        else "R" :: maps (fn (i, (l, t)) => [string_of_int i, l, text t]) (sort (string_ord o apply2 (#1 o #2)) (map_index I fs'))
      end
  | TCon ("bool", "bool", _) => ["B"]
  | TCon (name, id, args) =>
      (case Symtab.lookup (! Elab.printers) id of
        SOME NONE => ["X", name]
      | printer =>
          let
            val slot = (case printer of SOME (SOME t) => (case top_def t of Slot n => Elab.first_slot + n | _ => 0) | _ => 0);
            val (vars, cons) =
              (case Symtab.lookup (! Elab.type_cons) id of
                SOME l => l
              | NONE => the_default ([], []) (AList.lookup (op =) prim_cons id));
            val env = if length vars = length args then vars ~~ args else [];
            fun con (n, c: con, t) =
              [n, if #nullary c then "0" else "1", string_of_int (#num c), string_of_int (#flat c), if #nullary c then "0" else text (subst_ty env t)];
          in ["C", string_of_int slot, string_of_int (length args)] @ map text args @ [string_of_int (length cons)] @ maps con cons end));

fun table () = map #2 (Inttab.dest (! entries));

end;

end;
