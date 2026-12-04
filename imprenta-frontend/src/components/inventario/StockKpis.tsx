interface StockKpisProps {
  activos: number;
  // Solo los que ya están en o por debajo de su punto de reorden (desabasto)
  bajoReorden: number;
  // Los que todavía tienen existencia pero se acercan al punto de reorden
  porAgotarse: number;
  movimientos: number;
  mes: string;
}

const StockKpis = ({ activos, bajoReorden, porAgotarse, movimientos, mes }: StockKpisProps) => (
  <div className="stock-kpis">
    <div className="ui-card stock-kpi">
      <span className="ui-eyebrow">Materiales activos</span>
      <strong>{activos}</strong>
    </div>
    <div className={`ui-card stock-kpi ${bajoReorden > 0 ? "stock-kpi--alerta" : ""}`}>
      <span className="ui-eyebrow">Bajo punto de reorden</span>
      <strong>{bajoReorden}</strong>
      {porAgotarse > 0 && (
        <span className="stock-kpi__nota">
          y {porAgotarse} por agotarse
        </span>
      )}
    </div>
    <div className="ui-card stock-kpi">
      <span className="ui-eyebrow">Movimientos de {mes}</span>
      <strong>{movimientos}</strong>
    </div>
  </div>
);
export default StockKpis;
