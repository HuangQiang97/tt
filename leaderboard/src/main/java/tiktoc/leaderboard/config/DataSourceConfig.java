package tiktoc.leaderboard.config;

import com.alibaba.druid.spring.boot.autoconfigure.DruidDataSourceBuilder;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

import javax.sql.DataSource;

@Configuration
public class DataSourceConfig {

    @Primary
    @Bean(name = "relationDataSource")
    @ConfigurationProperties("spring.datasource.relation")
    public DataSource relationDataSource() {
        return DruidDataSourceBuilder.create().build();
    }

    @Bean(name = "kvDataSource")
    @ConfigurationProperties("spring.datasource.kv")
    public DataSource kvDataSource() {
        return DruidDataSourceBuilder.create().build();
    }

    @Primary
    @Bean(name = "relationSqlSessionFactory")
    public SqlSessionFactory relationSqlSessionFactory(@Qualifier("relationDataSource") DataSource dataSource) throws Exception {
        SqlSessionFactoryBean bean = new SqlSessionFactoryBean();
        bean.setDataSource(dataSource);
        // 合并多个Mapper XML文件路径，移除不存在的dao路径
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        bean.setMapperLocations(resolver.getResources("classpath*:tiktoc/**/mapper/*.xml"));
        return bean.getObject();
    }

    @Bean(name = "kvSqlSessionFactory")
    public SqlSessionFactory kvSqlSessionFactory(@Qualifier("kvDataSource") DataSource dataSource) throws Exception {
        SqlSessionFactoryBean bean = new SqlSessionFactoryBean();
        bean.setDataSource(dataSource);
        // 合并多个Mapper XML文件路径，移除不存在的dao路径
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        bean.setMapperLocations(resolver.getResources("classpath*:tiktoc/**/mapper/*.xml"));
        return bean.getObject();
    }

    @Primary
    @Bean(name = "relationSqlSessionTemplate")
    public SqlSessionTemplate relationSqlSessionTemplate(@Qualifier("relationSqlSessionFactory") SqlSessionFactory sqlSessionFactory) {
        return new SqlSessionTemplate(sqlSessionFactory);
    }

    @Bean(name = "kvSqlSessionTemplate")
    public SqlSessionTemplate kvSqlSessionTemplate(@Qualifier("kvSqlSessionFactory") SqlSessionFactory sqlSessionFactory) {
        return new SqlSessionTemplate(sqlSessionFactory);
    }

    @Primary
    @Bean(name = "relationTransactionManager")
    public DataSourceTransactionManager relationTransactionManager(@Qualifier("relationDataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean(name = "kvTransactionManager")
    public DataSourceTransactionManager kvTransactionManager(@Qualifier("kvDataSource") DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }
}
