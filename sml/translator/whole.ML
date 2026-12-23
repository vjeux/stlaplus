(*  Title:      whole.ML

What only the whole program decides: arguments of functors, order of loading, numbers of closures and values.
*)

structure Whole =
struct

open Core Program;

(* all functions *)

fun item_codes it =
  (case it of
    Fun (c, cs) => c :: cs
  | Eval (_, cs, _) => cs
  | Functor (_, its, _) => maps item_codes its
  | _ => []);

fun all_markers ps =
  let
    fun item it = (case it of Inst (m, _, _) => [m] | Functor (_, its, _) => maps item its | _ => []);
  in maps (fn p: program => maps item (#items p)) ps end;

fun marker_owner (Marker {owner, ...}) = owner;
fun marker_inst m = IM (m, Option.map (K IK) (marker_owner m));


(* the functions that stand for the arguments of functors *)

val impl_codes = Unsynchronized.ref (Symtab.empty: (code * code list) Symtab.table);  (*marker, path*)
fun impl_key m (Param {path, ...}) = string_of_int (marker_id m) ^ " " ^ path;

fun is_fun_param (Param {ty = Dump.TFun _, exn = false, ...}) = true | is_fun_param _ = false;

fun make_impl m (p as Param {name, ty, ...}) =
  let
    val (tys, r) = strip_fun ty;
    val count = Unsynchronized.ref 0;
    fun var () = new_var (Library.nth ["a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k"] (Unsynchronized.inc count - 1)) RV false;
    fun par ty = if is_unit ty then PN [] else if ty_size ty = 1 then P1 (var ()) else PN (map (fn _ => var ()) (1 upto ty_size ty));
    val pars = map par tys;
    fun arg (P1 v) = XVar v | arg (PN []) = XUnit | arg (PN vs) = XTuple (map XVar vs);
    val e = Simp.simplify (XApp (ent_cx (param_ent (marker_inst m) p), map arg pars));
    val owner = marker_owner m;
    val _ = Lift.new_codes := [];
    val body = Lift.split_apps (Lift.norm (Lift.lift_code owner (marker_name m ^ "." ^ name) Inttab.empty e));
    val inner = rev (! Lift.new_codes);
    val _ = List.app (fn Code {body = b, ...} => b := Lift.split_apps (Lift.norm (! b))) inner;
    val c = Code {id = new_id (), name = name, owner = owner, env = [], pars = pars, ret = rep_of r,
      body = Unsynchronized.ref body, ty = ty, loc = no_loc};
  in
    Unsynchronized.change impl_codes (Symtab.update (impl_key m p, (c, inner)));
    Unsynchronized.change Analysis.impls (Symtab.map_default (Analysis.param_key p, []) (cons c))
  end;


(* loading *)

val fctor_inits = Unsynchronized.ref (Inttab.empty: code Inttab.table);

(*A function with too many statements is refused, so many values are computed in several functions.*)
val init_parts = Unsynchronized.ref (Inttab.empty: code list Inttab.table);
val part_size = 12;

fun init_code owner name items =
  let
    fun new name body =
      Code {id = new_id (), name = name, owner = owner, env = [], pars = [], ret = RU, body = Unsynchronized.ref body, ty = Dump.TBad, loc = no_loc};
    fun step it e =
      (case it of
        Eval (XSet s, _, line) => XSeq (XSet s, e, line)
      | Eval (a, _, line) => XSeq (a, e, line)
      | Inst (m, i, l) =>
          (case Inttab.lookup (! fctor_inits) (fctor_id (marker_fctor m)) of
            SOME c => (case code_body c of XUnit => e | _ => XSeq (XCall (c, SOME (IM (m, i)), []), e, #l1 l))
          | NONE => raise Error ("no functor " ^ fctor_name (marker_fctor m), l))
      | _ => e);
    fun has_code it = (case it of Eval _ => true | Inst _ => true | _ => false);
    val items' = filter has_code items;
    fun chunks [] = [] | chunks its = let val (a, b) = chop part_size its in a :: chunks b end;
    val inst = Option.map (K IK) owner;
  in
    if length items' <= part_size then new name (fold_rev step items' XUnit)
    else
      let
        val parts = map_index (fn (i, its) => new (name ^ "_part" ^ string_of_int (i + 1)) (fold_rev step its XUnit)) (chunks items');
        val c = new name (fold_rev (fn p => fn e => XSeq (XCall (p, inst, []), e, 0)) parts XUnit);
      in Unsynchronized.change init_parts (Inttab.update (code_id c, parts)); c end
  end;

fun parts_of c = Inttab.lookup_list (! init_parts) (code_id c);

fun functor_init it =
  (case it of
    Functor (f, its, _) =>
      (List.app functor_init its;
        Unsynchronized.change fctor_inits (Inttab.update (fctor_id f, init_code (SOME f) (fctor_name f ^ ".init") its)))
  | _ => ());

end;
