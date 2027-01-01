package pl.edu.pw.ddm.platform.core.experiment

import org.springframework.stereotype.Controller
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.ResponseBody
import spock.lang.Specification

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post

class BusyInstanceInterceptorSpec extends Specification {

    @Controller
    static class Scatter {

        @ResponseBody
        @PostMapping('scatter/{instanceId}')
        String scatter(@PathVariable('instanceId') String instanceId) {
            'ok'
        }
    }

    def "refuses changes on an instance that runs an experiment"() {
        given:
        def runner = Stub(ExperimentRunner) { isBusy(_) >> { String id -> id == 'busy' } }
        def mvc = MockMvcBuilders.standaloneSetup(new Scatter()).addInterceptors(new BusyInstanceInterceptor(runner)).build()

        expect:
        mvc.perform(post('/scatter/busy')).andReturn().response.status == 409
        mvc.perform(post('/scatter/free')).andReturn().response.status == 200
    }

}
