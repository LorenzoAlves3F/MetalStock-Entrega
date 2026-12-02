package br.com.metalstock.entity;

import java.math.BigDecimal;
import java.time.Instant;

import br.com.metalstock.enums.StatusMovimentacao;
import br.com.metalstock.enums.TipoMovimentacao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "movimentacoes")
public class Movimentacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "material_id", nullable = false, updatable = false)
    private Material material;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "funcionario_id", nullable = false, updatable = false)
    private Funcionario funcionario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private TipoMovimentacao tipo;

    @Column(nullable = false, updatable = false, precision = 19, scale = 3)
    private BigDecimal quantidade;

    @Column(name = "data_movimentacao", nullable = false, updatable = false)
    private Instant dataMovimentacao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusMovimentacao status = StatusMovimentacao.EFETIVADA;

    @Column(name = "valor_total", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal valorTotal;

    @Column(name = "saldo_apos_movimentacao", nullable = false, updatable = false,
            precision = 19, scale = 3)
    private BigDecimal saldoAposMovimentacao;

    @Column(name = "data_cancelamento")
    private Instant dataCancelamento;

    protected Movimentacao() {
    }

    public Movimentacao(Material material, Funcionario funcionario, TipoMovimentacao tipo,
                        BigDecimal quantidade, Instant dataMovimentacao,
                        BigDecimal valorTotal, BigDecimal saldoAposMovimentacao) {
        this.material = material;
        this.funcionario = funcionario;
        this.tipo = tipo;
        this.quantidade = quantidade;
        this.dataMovimentacao = dataMovimentacao;
        this.valorTotal = valorTotal;
        this.saldoAposMovimentacao = saldoAposMovimentacao;
    }

    public Long getId() {
        return id;
    }

    public Material getMaterial() {
        return material;
    }

    public Funcionario getFuncionario() {
        return funcionario;
    }

    public TipoMovimentacao getTipo() {
        return tipo;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    public Instant getDataMovimentacao() {
        return dataMovimentacao;
    }

    public StatusMovimentacao getStatus() {
        return status;
    }

    public void setStatus(StatusMovimentacao status) {
        this.status = status;
    }

    public BigDecimal getValorTotal() {
        return valorTotal;
    }

    public BigDecimal getSaldoAposMovimentacao() {
        return saldoAposMovimentacao;
    }

    public Instant getDataCancelamento() {
        return dataCancelamento;
    }

    public void setDataCancelamento(Instant dataCancelamento) {
        this.dataCancelamento = dataCancelamento;
    }
}
