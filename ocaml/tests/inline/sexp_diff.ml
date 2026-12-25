(* Stands for the library sexp_diff: tlapm's test programs call it when two trees are not the same. It does not show them. *)

module Diff = struct
  type t =
    | Same of Sexplib0.Sexp.t
    | Add of Sexplib0.Sexp.t
    | Delete of Sexplib0.Sexp.t
    | Replace of Sexplib0.Sexp.t * Sexplib0.Sexp.t
    | Enclose of t list
end

module Algo = struct
  module Cache = struct
    type t = unit
  end

  let diff ~original ~updated ?cache:(_ : Cache.t option) () : Diff.t = Replace (original, updated)
end

module Display = struct
  module Display_options = struct
    module Layout = struct
      type t = Single_column | Two_column
    end

    type t = unit

    let create ?collapse_threshold:(_ : int option) ?num_shown:(_ : int option) (_ : Layout.t) : t = ()
  end

  let display_with_ansi_colors (_ : Display_options.t) (_ : Diff.t) = "the two trees are not the same"
end
